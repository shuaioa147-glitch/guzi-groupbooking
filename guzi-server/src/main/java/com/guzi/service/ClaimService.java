package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guzi.auth.StpBuyerUtil;
import com.guzi.common.constant.MessageConstant;
import com.guzi.common.constant.RedisKeyConstant;
import com.guzi.common.enums.FundStatusEnum;
import com.guzi.common.enums.HeatTagEnum;
import com.guzi.common.enums.PhysicalStatusEnum;
import com.guzi.common.enums.PoolStatusEnum;
import com.guzi.common.exception.BusinessException;
import com.guzi.mapper.ClaimItemMapper;
import com.guzi.mapper.GroupPoolMapper;
import com.guzi.mapper.RoleSkuMapper;
import com.guzi.pojo.dto.ClaimSubmitDTO;
import com.guzi.pojo.entity.ClaimItem;
import com.guzi.pojo.entity.GroupPool;
import com.guzi.pojo.entity.RoleSku;
import com.guzi.pojo.vo.ClaimResultItemVO;
import com.guzi.pojo.vo.SkuQueueVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 买家高并发抢坑排表与候补队列核心服务（板块四核心）
 * 核心链路：
 * 1. 商品池状态校验 + 防刷去重校验；
 * 2. 热捆冷前置强校验：coldCount >= hotCount * bindRatio；
 * 3. 执行 Redis Lua 脚本原子写入 ZSET 并返回毫秒级顺位；
 * 4. 顺位 <= totalSlots -> 拿到正式坑位（落库 claim_item + 锁坑 + 15 分钟定金倒计时）；
 *    顺位 >  totalSlots -> 自动进入候补队列，不报错拒绝，等待前序跑单自动递补！
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimService {

    private final GroupPoolMapper groupPoolMapper;
    private final RoleSkuMapper roleSkuMapper;
    private final ClaimItemMapper claimItemMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final GroupPoolService groupPoolService;
    private final DepositTimeoutService depositTimeoutService;

    /**
     * 静态预加载 Lua 脚本（类初始化时加载一次，避免每次抢坑重复读硬盘）
     */
    private static final DefaultRedisScript<Long> CLAIM_QUEUE_SCRIPT;

    static {
        CLAIM_QUEUE_SCRIPT = new DefaultRedisScript<>();
        CLAIM_QUEUE_SCRIPT.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/claim_queue.lua")));
        CLAIM_QUEUE_SCRIPT.setResultType(Long.class);
    }

    /**
     * 1. 买家提交抢坑排表（支持热捆冷多角色组合）
     */
    @Transactional(rollbackFor = Exception.class)
    public List<ClaimResultItemVO> submitClaim(ClaimSubmitDTO dto) {
        Long userId = StpBuyerUtil.getLoginId();

        // Step 1：校验商品池存在且处于“排表中(2)”状态，未过截团时间
        GroupPool pool = groupPoolMapper.selectById(dto.getPoolId());
        if (pool == null) {
            throw new BusinessException("拼团商品池不存在");
        }
        if (!PoolStatusEnum.OPENING.getCode().equals(pool.getPoolStatus())) {
            throw new BusinessException("当前拼团池未处于排表状态，无法认领");
        }
        if (LocalDateTime.now().isAfter(pool.getCloseTime())) {
            throw new BusinessException("该拼团已过截团时间");
        }

        // Step 2：去重并校验勾选的角色全部属于该拼团池（防前端重复传同一个冷角 ID 凑捆绑数！）
        Set<Long> uniqueSkuIds = new LinkedHashSet<>(dto.getSkuIds());
        List<RoleSku> selectedSkus = roleSkuMapper.selectList(
                new LambdaQueryWrapper<RoleSku>()
                        .eq(RoleSku::getPoolId, pool.getId())
                        .in(RoleSku::getId, uniqueSkuIds)
        );
        if (selectedSkus.size() != uniqueSkuIds.size()) {
            throw new BusinessException("勾选的角色包含非法或不属于当前拼团池的 SKU");
        }

        // Step 3：热捆冷配比前置强校验（coldCount >= hotCount * bindRatio）
        validateHeatBindRule(pool, selectedSkus);

        // Step 4：逐个角色执行 Redis Lua 脚本原子抢坑，并根据顺位决定“正式坑位”还是“候补队列”
        List<ClaimResultItemVO> results = new ArrayList<>();
        long nowMillis = System.currentTimeMillis();
        boolean anySlotLocked = false;

        for (RoleSku sku : selectedSkus) {
            String queueKey = RedisKeyConstant.SKU_QUEUE_PREFIX + sku.getId();
            Long rank = stringRedisTemplate.execute(
                    CLAIM_QUEUE_SCRIPT,
                    Collections.singletonList(queueKey),
                    String.valueOf(userId),
                    String.valueOf(nowMillis)
            );

            if (rank == null || rank == -1L) {
                throw new BusinessException("你已经排过角色 [" + sku.getRoleName() + "] 了，请勿重复占坑");
            }

            if (rank <= sku.getTotalSlots()) {
                // 【正式坑位】数据库乐观条件更新锁定坑位（双重保险防超卖）
                int updated = roleSkuMapper.update(null,
                        new LambdaUpdateWrapper<RoleSku>()
                                .eq(RoleSku::getId, sku.getId())
                                .lt(RoleSku::getLockedSlots, sku.getTotalSlots())
                                .setSql("locked_slots = locked_slots + 1")
                );
                if (updated == 0) {
                    // 极端并发下若数据库坑位已被锁满，则降级为候补提示
                    results.add(buildWaitlistResult(sku, rank.intValue()));
                    continue;
                }

                // 生成认领明细（附带商品快照 + 定金/尾款拆分 + 双轨初始状态 + 15 分钟定金倒计时）
                ClaimItem item = createOfficialClaimItem(pool, sku, userId, rank.intValue());
                anySlotLocked = true;

                results.add(ClaimResultItemVO.builder()
                        .skuId(sku.getId())
                        .roleName(sku.getRoleName())
                        .resultType("LOCKED")
                        .queueRank(rank.intValue())
                        .claimNo(item.getClaimNo())
                        .depositAmount(item.getDepositAmount())
                        .depositExpireTime(item.getDepositExpireTime())
                        .message("抢坑成功！你是第 " + rank + " 顺位，请在 15 分钟内支付定金 " + item.getDepositAmount() + " 元")
                        .build());
            } else {
                // 【候补队列】不报错拒绝，保留在 Redis ZSET 中等待前序跑单自动递补
                results.add(buildWaitlistResult(sku, rank.intValue()));
            }
        }

        // 如果有正式坑位被锁定，清理商品池详情缓存，让后续买家看到最新剩余坑位数
        if (anySlotLocked) {
            groupPoolService.evictPoolCache(pool.getId());
        }
        return results;
    }

    /**
     * 2. 查看某个角色的实时排表顺位榜与候补名单（直接从 Redis ZSET 读）
     */
    public SkuQueueVO getSkuQueue(Long skuId) {
        RoleSku sku = roleSkuMapper.selectById(skuId);
        if (sku == null) {
            throw new BusinessException("角色 SKU 不存在");
        }
        String queueKey = RedisKeyConstant.SKU_QUEUE_PREFIX + skuId;
        Set<String> allMembers = stringRedisTemplate.opsForZSet().range(queueKey, 0, -1);

        List<String> official = new ArrayList<>();
        List<String> waitlist = new ArrayList<>();
        if (allMembers != null) {
            int index = 0;
            for (String member : allMembers) {
                index++;
                if (index <= sku.getTotalSlots()) {
                    official.add(member);
                } else {
                    waitlist.add(member);
                }
            }
        }

        return SkuQueueVO.builder()
                .skuId(sku.getId())
                .roleName(sku.getRoleName())
                .totalSlots(sku.getTotalSlots())
                .officialQueue(official)
                .waitlistQueue(waitlist)
                .build();
    }

    /**
     * 3. 查询当前登录买家的全部认领明细
     */
    public List<ClaimItem> listMyClaims() {
        Long userId = StpBuyerUtil.getLoginId();
        return claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getUserId, userId)
                        .orderByDesc(ClaimItem::getCreateTime)
        );
    }

    /**
     * 校验热捆冷配比规则：冷角数量 >= 热角数量 * bindRatio
     */
    private void validateHeatBindRule(GroupPool pool, List<RoleSku> selectedSkus) {
        if (pool.getBindRatio() == null || pool.getBindRatio() <= 0) {
            return;
        }
        long hotCount = selectedSkus.stream()
                .filter(s -> HeatTagEnum.HOT.getCode().equals(s.getHeatTag()))
                .count();
        long coldCount = selectedSkus.stream()
                .filter(s -> HeatTagEnum.COLD.getCode().equals(s.getHeatTag()))
                .count();

        long requiredCold = hotCount * pool.getBindRatio();
        if (coldCount < requiredCold) {
            throw new BusinessException(
                    MessageConstant.BIND_RULE_NOT_SATISFIED
                            + "（当前选了 " + hotCount + " 个热角，按 1:" + pool.getBindRatio()
                            + " 规则至少需捆绑 " + requiredCold + " 个冷角，目前仅选了 " + coldCount + " 个）"
            );
        }
    }

    /**
     * 为正式坑位落库认领明细（含快照 + 定金尾款拆分 + 双轨初始状态）
     */
    private ClaimItem createOfficialClaimItem(GroupPool pool, RoleSku sku, Long userId, int rank) {
        BigDecimal unitPrice = sku.getPrice();
        // 定金 = 单价 * 定金比例（四舍五入保留两位小数）
        BigDecimal depositAmount = unitPrice.multiply(pool.getDepositRate()).setScale(2, RoundingMode.HALF_UP);
        // 尾款 = 单价 - 定金（保证 定金 + 尾款 严格等于 单价，绝不差 1 分钱）
        BigDecimal balanceAmount = unitPrice.subtract(depositAmount);

        ClaimItem item = new ClaimItem();
        item.setClaimNo("CLM" + System.currentTimeMillis() + (100 + new Random().nextInt(900)));
        item.setPoolId(pool.getId());
        item.setSkuId(sku.getId());
        item.setUserId(userId);
        // 商品快照
        item.setPoolTitle(pool.getTitle());
        item.setRoleName(sku.getRoleName());
        item.setRoleImage(sku.getRoleImage());
        item.setUnitPrice(unitPrice);
        item.setDepositAmount(depositAmount);
        item.setBalanceAmount(balanceAmount);
        item.setQueueRank(rank);
        // 15 分钟定金支付截止倒计时
        item.setDepositExpireTime(LocalDateTime.now().plusMinutes(15));
        // 初始化双轨状态：资金待付定金(0) + 物理预售未发(0)
        item.setFundStatus(FundStatusEnum.WAIT_DEPOSIT.getCode());
        item.setPhysicalStatus(PhysicalStatusEnum.PRESALE_NOT_SHIPPED.getCode());

        claimItemMapper.insert(item);
        // 投递 Redisson 延迟队列，到期自动触发超时释放与候补递补
        depositTimeoutService.scheduleDepositTimeout(item.getId());
        return item;
    }

    private ClaimResultItemVO buildWaitlistResult(RoleSku sku, int rank) {
        int waitlistOrder = rank - sku.getTotalSlots();
        return ClaimResultItemVO.builder()
                .skuId(sku.getId())
                .roleName(sku.getRoleName())
                .resultType("WAITLIST")
                .queueRank(rank)
                .message("正式坑位已满，你已自动进入候补第 " + waitlistOrder + " 位（总顺位第 " + rank + "），若前序跑单将自动递补！")
                .build();
    }
}
