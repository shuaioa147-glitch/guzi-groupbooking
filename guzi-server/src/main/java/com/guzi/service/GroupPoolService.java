package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guzi.aspect.AdminAuditLog;
import com.guzi.auth.StpLeaderUtil;
import com.guzi.common.constant.MessageConstant;
import com.guzi.common.constant.RedisKeyConstant;
import com.guzi.common.enums.HeatTagEnum;
import com.guzi.common.enums.PoolStatusEnum;
import com.guzi.common.exception.BusinessException;
import com.guzi.common.result.PageResult;
import com.guzi.mapper.GroupPoolMapper;
import com.guzi.mapper.IpCategoryMapper;
import com.guzi.mapper.RoleSkuMapper;
import com.guzi.pojo.dto.GroupPoolCreateDTO;
import com.guzi.pojo.dto.RolePriceUpdateDTO;
import com.guzi.pojo.dto.RoleSkuSaveDTO;
import com.guzi.pojo.entity.GroupPool;
import com.guzi.pojo.entity.IpCategory;
import com.guzi.pojo.entity.RoleSku;
import com.guzi.pojo.vo.GroupPoolDetailVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 拼团商品池与规则配置核心服务（B 端核心）
 * 包含三大核心企业级逻辑：
 * 1. 一对多整盒建模 + @Transactional 事务原子落库；
 * 2. 整盒防亏本硬校验：SUM(sku.price * sku.totalSlots) >= pool.boxCost；
 * 3. 热捆冷配置合理性校验：coldSlots >= hotSlots * bindRatio（提前拦截死团配置）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GroupPoolService {

    private final GroupPoolMapper groupPoolMapper;
    private final RoleSkuMapper roleSkuMapper;
    private final IpCategoryMapper ipCategoryMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * 1. 创建拼团商品池草稿（主表 + N 条角色 SKU 事务原子保存）
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createDraft(GroupPoolCreateDTO dto) {
        // 校验 IP 分类存在
        IpCategory category = ipCategoryMapper.selectById(dto.getCategoryId());
        if (category == null) {
            throw new BusinessException("关联的 IP 分类不存在");
        }
        if (!dto.getCloseTime().isAfter(dto.getOpenTime())) {
            throw new BusinessException("截团时间必须晚于开团时间");
        }
        // 校验角色热度标签是否合法
        for (RoleSkuSaveDTO skuDto : dto.getSkus()) {
            if (!HeatTagEnum.isValid(skuDto.getHeatTag())) {
                throw new BusinessException("角色 [" + skuDto.getRoleName() + "] 热度标签非法，仅支持 HOT/NORMAL/COLD");
            }
        }

        // 先插主表 group_pool，MyBatis-Plus 自动把数据库自增主键回填到 pool.id
        GroupPool pool = new GroupPool();
        BeanUtils.copyProperties(dto, pool);
        pool.setLeaderId(StpLeaderUtil.getLoginId());
        pool.setPoolStatus(PoolStatusEnum.DRAFT.getCode());
        groupPoolMapper.insert(pool);

        // 再插子表 role_sku，全部绑定刚刚生成的 pool.id
        for (RoleSkuSaveDTO skuDto : dto.getSkus()) {
            RoleSku sku = new RoleSku();
            BeanUtils.copyProperties(skuDto, sku);
            sku.setPoolId(pool.getId());
            sku.setLockedSlots(0);
            roleSkuMapper.insert(sku);
        }
        return pool.getId();
    }

    /**
     * 2. 发布开团（草稿 -> 排表中）
     * 必须通过“整盒防亏本硬校验”和“热捆冷配比合理性校验”，并由 @AdminAuditLog 自动写入审计日志！
     */
    @AdminAuditLog(actionType = "PUBLISH_POOL")
    @Transactional(rollbackFor = Exception.class)
    public void publishPool(Long poolId) {
        GroupPool pool = getPoolOrThrow(poolId);
        if (!PoolStatusEnum.DRAFT.getCode().equals(pool.getPoolStatus())
                && !PoolStatusEnum.PREHEAT.getCode().equals(pool.getPoolStatus())) {
            throw new BusinessException("只有草稿或预热中的拼团池才能发布开团");
        }

        List<RoleSku> skus = listSkusByPoolId(poolId);
        if (skus.isEmpty()) {
            throw new BusinessException("商品池下没有任何角色 SKU，禁止发布");
        }

        // 核心校验一：整盒防亏本公式 SUM(price * totalSlots) >= boxCost
        validateNoLossPricing(pool, skus);

        // 核心校验二：热捆冷配比防死团校验 coldSlots >= hotSlots * bindRatio
        validateBindRuleFeasibility(pool, skus);

        // 校验通过，状态推进为“排表中(2)”
        GroupPool toUpdate = new GroupPool();
        toUpdate.setId(poolId);
        toUpdate.setPoolStatus(PoolStatusEnum.OPENING.getCode());
        groupPoolMapper.updateById(toUpdate);

        // Cache-Aside 缓存一致性：数据库更新后，主动清理该商品池的 Redis 缓存
        evictPoolCache(poolId);
    }

    /**
     * 3. 团长调整单个角色价格（高敏操作：写审计日志 + 重新校验整盒不亏本）
     */
    @AdminAuditLog(actionType = "UPDATE_PRICE")
    @Transactional(rollbackFor = Exception.class)
    public void updateRolePrice(Long poolId, RolePriceUpdateDTO dto) {
        GroupPool pool = getPoolOrThrow(poolId);
        if (PoolStatusEnum.SUCCEEDED.getCode().equals(pool.getPoolStatus())
                || PoolStatusEnum.ABORTED.getCode().equals(pool.getPoolStatus())
                || PoolStatusEnum.FINISHED.getCode().equals(pool.getPoolStatus())) {
            throw new BusinessException("已成团/流团/完结的商品池不允许再调价");
        }

        List<RoleSku> skus = listSkusByPoolId(poolId);
        RoleSku targetSku = skus.stream()
                .filter(s -> s.getId().equals(dto.getSkuId()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("该角色 SKU 不属于当前拼团池"));

        // 模拟把目标角色改成新价格，立刻做整盒防亏本核算（如果是已发布的池，绝不允许调价后低于成本！）
        targetSku.setPrice(dto.getNewPrice());
        if (PoolStatusEnum.OPENING.getCode().equals(pool.getPoolStatus())) {
            validateNoLossPricing(pool, skus);
        }

        RoleSku toUpdate = new RoleSku();
        toUpdate.setId(targetSku.getId());
        toUpdate.setPrice(dto.getNewPrice());
        roleSkuMapper.updateById(toUpdate);

        // 调价后必须清理 Redis 缓存，防止 C 端买家看到过期价格
        evictPoolCache(poolId);
    }

    /**
     * 4. 分页查询拼团商品池列表（MyBatis-Plus 内置分页插件落地）
     */
    public PageResult<GroupPool> pageQuery(int pageNum, int pageSize, Long categoryId, String title, Integer poolStatus) {
        Page<GroupPool> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<GroupPool> wrapper = new LambdaQueryWrapper<GroupPool>()
                .eq(categoryId != null, GroupPool::getCategoryId, categoryId)
                .like(StringUtils.hasText(title), GroupPool::getTitle, title)
                .eq(poolStatus != null, GroupPool::getPoolStatus, poolStatus)
                .orderByDesc(GroupPool::getCreateTime);

        Page<GroupPool> result = groupPoolMapper.selectPage(page, wrapper);
        return new PageResult<>(result.getTotal(), result.getRecords());
    }

    /**
     * 5. 查询拼团商品池详情（聚合名下所有角色 SKU + 自动测算满团销售额与盈亏差额）
     */
    public GroupPoolDetailVO getDetail(Long poolId) {
        GroupPool pool = getPoolOrThrow(poolId);
        List<RoleSku> skus = listSkusByPoolId(poolId);

        BigDecimal totalRevenue = calculateTotalRevenue(skus);
        BigDecimal profit = totalRevenue.subtract(pool.getBoxCost());

        GroupPoolDetailVO vo = new GroupPoolDetailVO();
        BeanUtils.copyProperties(pool, vo);
        vo.setExpectedTotalRevenue(totalRevenue);
        vo.setExpectedProfit(profit);
        vo.setSkus(skus);
        return vo;
    }

    /**
     * 6. C 端查询所有正在排表中的商品池列表
     */
    public List<GroupPool> listOpeningPools() {
        return groupPoolMapper.selectList(
                new LambdaQueryWrapper<GroupPool>()
                        .eq(GroupPool::getPoolStatus, PoolStatusEnum.OPENING.getCode())
                        .orderByDesc(GroupPool::getCreateTime)
        );
    }

    /**
     * 7. C 端高并发查看商品池详情（Redis 旁路缓存加速）
     * 底层逻辑：先查 Redis -> 命中直接返回（毫秒级，零数据库压力）-> 未命中再查 MySQL 并回写 Redis（设置 10 分钟过期）。
     */
    public GroupPoolDetailVO getDetailWithCache(Long poolId) {
        String cacheKey = RedisKeyConstant.POOL_DETAIL_PREFIX + poolId;
        String cachedJson = stringRedisTemplate.opsForValue().get(cacheKey);
        if (StringUtils.hasText(cachedJson)) {
            try {
                log.info("商品池详情命中 Redis 缓存: poolId={}", poolId);
                return objectMapper.readValue(cachedJson, GroupPoolDetailVO.class);
            } catch (Exception ex) {
                log.warn("反序列化 Redis 商品池缓存失败，降级查库: poolId={}", poolId, ex);
            }
        }

        // 未命中缓存 -> 查数据库
        GroupPoolDetailVO detail = getDetail(poolId);
        try {
            stringRedisTemplate.opsForValue().set(
                    cacheKey,
                    objectMapper.writeValueAsString(detail),
                    10,
                    TimeUnit.MINUTES
            );
            log.info("商品池详情未命中缓存，已查库并回写 Redis: poolId={}", poolId);
        } catch (Exception ex) {
            log.warn("回写商品池缓存失败: poolId={}", poolId, ex);
        }
        return detail;
    }

    /**
     * 主动清理指定商品池的 Redis 缓存（保障数据库与缓存一致性）
     */
    public void evictPoolCache(Long poolId) {
        stringRedisTemplate.delete(RedisKeyConstant.POOL_DETAIL_PREFIX + poolId);
        log.info("已清理商品池 Redis 缓存: poolId={}", poolId);
    }

    /**
     * 核心防亏本校验：SUM(sku.price * sku.totalSlots) >= pool.boxCost
     */
    private void validateNoLossPricing(GroupPool pool, List<RoleSku> skus) {
        BigDecimal totalRevenue = calculateTotalRevenue(skus);
        if (totalRevenue.compareTo(pool.getBoxCost()) < 0) {
            throw new BusinessException(
                    MessageConstant.POOL_PRICE_BELOW_COST
                            + "（当前满团总售价：" + totalRevenue + " 元，低于整盒成本：" + pool.getBoxCost() + " 元）"
            );
        }
    }

    /**
     * 热捆冷防死团校验：如果配置了 1 热捆 N 冷，池内冷角总坑位必须 >= 热角总坑位 * bindRatio
     */
    private void validateBindRuleFeasibility(GroupPool pool, List<RoleSku> skus) {
        if (pool.getBindRatio() == null || pool.getBindRatio() <= 0) {
            return;
        }
        int hotSlots = skus.stream()
                .filter(s -> HeatTagEnum.HOT.getCode().equals(s.getHeatTag()))
                .mapToInt(RoleSku::getTotalSlots)
                .sum();
        int coldSlots = skus.stream()
                .filter(s -> HeatTagEnum.COLD.getCode().equals(s.getHeatTag()))
                .mapToInt(RoleSku::getTotalSlots)
                .sum();

        int requiredCold = hotSlots * pool.getBindRatio();
        if (coldSlots < requiredCold) {
            throw new BusinessException(
                    "热捆冷配比配置不合理：热门角色共 " + hotSlots + " 坑，按 1:" + pool.getBindRatio()
                            + " 至少需要 " + requiredCold + " 个冷门坑位，但当前仅有 " + coldSlots + " 个"
            );
        }
    }

    private BigDecimal calculateTotalRevenue(List<RoleSku> skus) {
        BigDecimal total = BigDecimal.ZERO;
        for (RoleSku sku : skus) {
            BigDecimal subTotal = sku.getPrice().multiply(BigDecimal.valueOf(sku.getTotalSlots()));
            total = total.add(subTotal);
        }
        return total;
    }

    private GroupPool getPoolOrThrow(Long poolId) {
        GroupPool pool = groupPoolMapper.selectById(poolId);
        if (pool == null) {
            throw new BusinessException("拼团商品池不存在");
        }
        return pool;
    }

    private List<RoleSku> listSkusByPoolId(Long poolId) {
        return roleSkuMapper.selectList(
                new LambdaQueryWrapper<RoleSku>()
                        .eq(RoleSku::getPoolId, poolId)
                        .orderByAsc(RoleSku::getId)
        );
    }
}
