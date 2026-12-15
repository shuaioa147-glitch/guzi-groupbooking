package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guzi.common.constant.RedisKeyConstant;
import com.guzi.common.enums.FundStatusEnum;
import com.guzi.common.enums.PhysicalStatusEnum;
import com.guzi.common.enums.PoolStatusEnum;
import com.guzi.mapper.BuyerUserMapper;
import com.guzi.mapper.ClaimItemMapper;
import com.guzi.mapper.GroupPoolMapper;
import com.guzi.mapper.RoleSkuMapper;
import com.guzi.pojo.entity.BuyerUser;
import com.guzi.pojo.entity.ClaimItem;
import com.guzi.pojo.entity.GroupPool;
import com.guzi.pojo.entity.RoleSku;
import com.guzi.ws.GuziWebSocketServer;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBlockingQueue;
import org.redisson.api.RDelayedQueue;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 跑单超时自动释放与候补递补引擎（板块七核心亮点）
 * 双重保障机制：
 * 1. 【主链路】Redisson RDelayedQueue 延迟队列：精确到秒触发超时释放与候补递补；
 * 2. 【兜底链路】Spring Task 每分钟低频巡检：防止极端宕机或消息丢失导致漏单。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DepositTimeoutService {

    private static final String DELAY_QUEUE_NAME = "guzi:delay:deposit_timeout";

    private final RedissonClient redissonClient;
    private final ClaimItemMapper claimItemMapper;
    private final GroupPoolMapper groupPoolMapper;
    private final RoleSkuMapper roleSkuMapper;
    private final BuyerUserMapper buyerUserMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final GroupPoolService groupPoolService;

    @Value("${guzi.deposit-timeout-seconds:900}")
    private long depositTimeoutSeconds;

    private volatile boolean running = true;

    /**
     * 1. 投递定金超时延迟任务（精准倒计时）
     */
    public void scheduleDepositTimeout(Long claimItemId) {
        try {
            RBlockingQueue<Long> blockingQueue = redissonClient.getBlockingQueue(DELAY_QUEUE_NAME);
            RDelayedQueue<Long> delayedQueue = redissonClient.getDelayedQueue(blockingQueue);
            delayedQueue.offer(claimItemId, depositTimeoutSeconds, TimeUnit.SECONDS);
            log.info("已投递 Redisson 定金超时延迟任务: claimItemId={}, delay={}s", claimItemId, depositTimeoutSeconds);
        } catch (Exception ex) {
            log.warn("投递 Redisson 延迟任务失败（将由 Spring Task 兜底）: claimItemId={}", claimItemId, ex);
        }
    }

    /**
     * 2. 项目启动后自动开启后台守护线程，实时消费 Redisson 延迟队列到期的认领单
     */
    @PostConstruct
    public void startDelayQueueConsumer() {
        Thread consumerThread = new Thread(() -> {
            RBlockingQueue<Long> blockingQueue = redissonClient.getBlockingQueue(DELAY_QUEUE_NAME);
            while (running) {
                try {
                    // 阻塞等待，直到有任务到期才唤醒，零 CPU 空转
                    Long claimItemId = blockingQueue.take();
                    log.info("Redisson 延迟队列触发定金超时检查: claimItemId={}", claimItemId);
                    handleDepositTimeout(claimItemId);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception ex) {
                    log.error("消费定金超时延迟任务异常: ", ex);
                }
            }
        }, "guzi-delay-queue-consumer");
        consumerThread.setDaemon(true);
        consumerThread.start();
    }

    @PreDestroy
    public void stopConsumer() {
        running = false;
    }

    /**
     * 3. Spring Task 低频兜底定时任务（每 60 秒扫一次超时未付的漏网之鱼）
     */
    @Scheduled(fixedDelay = 60000)
    public void fallbackScanTimeoutClaims() {
        List<ClaimItem> expiredItems = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getFundStatus, FundStatusEnum.WAIT_DEPOSIT.getCode())
                        .lt(ClaimItem::getDepositExpireTime, LocalDateTime.now())
        );
        if (!expiredItems.isEmpty()) {
            log.info("Spring Task 兜底巡检发现 {} 条超时未付定金明细，开始自动处理", expiredItems.size());
            for (ClaimItem item : expiredItems) {
                try {
                    handleDepositTimeout(item.getId());
                } catch (Exception ex) {
                    log.error("兜底处理超时单失败: claimItemId={}", item.getId(), ex);
                }
            }
        }
    }

    /**
     * 4. 核心跑单自愈算法：条件更新防撞车 -> 扣跑单信用分 -> ZSET 递补下一候补 -> WebSocket 通知上位！
     *
     * @return 处理结果说明（便于管理端演示接口直接展示）
     */
    @Transactional(rollbackFor = Exception.class)
    public String handleDepositTimeout(Long claimItemId) {
        ClaimItem item = claimItemMapper.selectById(claimItemId);
        if (item == null || !FundStatusEnum.WAIT_DEPOSIT.getCode().equals(item.getFundStatus())) {
            return "该认领单已支付或已处理，无需释放";
        }

        // Step 1：【防并发撞车核心】条件更新：只有 fund_status 仍为 0 时才释放，防止与买家卡点支付冲突！
        int updated = claimItemMapper.update(null,
                new LambdaUpdateWrapper<ClaimItem>()
                        .eq(ClaimItem::getId, claimItemId)
                        .eq(ClaimItem::getFundStatus, FundStatusEnum.WAIT_DEPOSIT.getCode())
                        .set(ClaimItem::getFundStatus, FundStatusEnum.TIMEOUT_RELEASED.getCode())
        );
        if (updated == 0) {
            return "并发拦截：买家刚好在临界点完成了支付，取消释放";
        }

        // Step 2：扣除跑单买家 10 分信用分（最低扣到 0 分）
        buyerUserMapper.update(null,
                new LambdaUpdateWrapper<BuyerUser>()
                        .eq(BuyerUser::getId, item.getUserId())
                        .setSql("credit_score = GREATEST(credit_score - 10, 0)")
        );

        // Step 3：从 Redis ZSET 排表队列中移除跑单买家
        String queueKey = RedisKeyConstant.SKU_QUEUE_PREFIX + item.getSkuId();
        stringRedisTemplate.opsForZSet().remove(queueKey, String.valueOf(item.getUserId()));

        // 检查商品池是否仍在“排表中(2)”，若已成团/流团则不再递补
        GroupPool pool = groupPoolMapper.selectById(item.getPoolId());
        RoleSku sku = roleSkuMapper.selectById(item.getSkuId());
        if (pool == null || sku == null || !PoolStatusEnum.OPENING.getCode().equals(pool.getPoolStatus())) {
            return "跑单单据已释放并扣除信用分（商品池非排表状态，无需递补）";
        }

        // Step 4：按 ZSET 毫秒顺位查找第一位尚未获得有效正式名额的候补买家
        Set<String> members = stringRedisTemplate.opsForZSet().range(queueKey, 0, -1);
        Long nextBuyerId = findFirstWaitlistBuyer(sku.getId(), members);

        if (nextBuyerId != null) {
            // 【触发自动递补上位】为候补买家生成新的待付定金认领明细
            ClaimItem nextClaim = createPromotedClaimItem(pool, sku, nextBuyerId, item.getQueueRank());

            // 递归投递新的 15 分钟定金倒计时（如果第 2 位也跑单，自动再递补给第 3 位！）
            scheduleDepositTimeout(nextClaim.getId());

            // 通过 WebSocket 立刻推送上位喜讯给候补买家！
            String wsMsg = """
                    {"type":"WAITLIST_PROMOTED","claimItemId":"%s","claimNo":"%s","roleName":"%s","depositAmount":"%s","message":"恭喜！前序买家跑单，你候补的【%s】已自动递补上位，请尽快支付定金 %s 元！"}
                    """.formatted(
                    nextClaim.getId(), nextClaim.getClaimNo(), sku.getRoleName(),
                    nextClaim.getDepositAmount(), sku.getRoleName(), nextClaim.getDepositAmount()
            ).trim();
            GuziWebSocketServer.pushToBuyer(nextBuyerId, wsMsg);

            log.info("跑单自动递补成功: 跑单买家={} -> 递补上位买家={}, 角色={}, 新单号={}",
                    item.getUserId(), nextBuyerId, sku.getRoleName(), nextClaim.getClaimNo());
            return "跑单释放成功！已扣除原买家信用分，并自动递补给候补买家 ID=" + nextBuyerId + "（新单号：" + nextClaim.getClaimNo() + "），已发送 WebSocket 通知";
        } else {
            // 当前无人候补 -> 归还 1 个坑位到数据库，并清理商品池缓存
            roleSkuMapper.update(null,
                    new LambdaUpdateWrapper<RoleSku>()
                            .eq(RoleSku::getId, sku.getId())
                            .gt(RoleSku::getLockedSlots, 0)
                            .setSql("locked_slots = locked_slots - 1")
            );
            groupPoolService.evictPoolCache(pool.getId());
            return "跑单释放成功！当前无候补排队人员，已自动归还 1 个正式坑位";
        }
    }

    /**
     * 在 ZSET 排表顺位中，找出第一个尚未拥有有效认领单的候补买家
     */
    private Long findFirstWaitlistBuyer(Long skuId, Set<String> zsetMembers) {
        if (zsetMembers == null || zsetMembers.isEmpty()) {
            return null;
        }
        // 查出当前该 SKU 所有有效认领单（待付定金0 / 已付定金1 / 已结清2）的买家 ID
        List<ClaimItem> activeClaims = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getSkuId, skuId)
                        .in(ClaimItem::getFundStatus,
                                FundStatusEnum.WAIT_DEPOSIT.getCode(),
                                FundStatusEnum.DEPOSIT_PAID.getCode(),
                                FundStatusEnum.FULLY_PAID.getCode())
        );
        Set<Long> activeUserIds = activeClaims.stream().map(ClaimItem::getUserId).collect(java.util.stream.Collectors.toSet());

        for (String member : zsetMembers) {
            Long candidateId = Long.valueOf(member);
            if (!activeUserIds.contains(candidateId)) {
                return candidateId;
            }
        }
        return null;
    }

    private ClaimItem createPromotedClaimItem(GroupPool pool, RoleSku sku, Long buyerId, Integer inheritedRank) {
        BigDecimal unitPrice = sku.getPrice();
        BigDecimal depositAmount = unitPrice.multiply(pool.getDepositRate()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal balanceAmount = unitPrice.subtract(depositAmount);

        ClaimItem next = new ClaimItem();
        next.setClaimNo("CLM" + System.currentTimeMillis() + (100 + new Random().nextInt(900)));
        next.setPoolId(pool.getId());
        next.setSkuId(sku.getId());
        next.setUserId(buyerId);
        next.setPoolTitle(pool.getTitle());
        next.setRoleName(sku.getRoleName());
        next.setRoleImage(sku.getRoleImage());
        next.setUnitPrice(unitPrice);
        next.setDepositAmount(depositAmount);
        next.setBalanceAmount(balanceAmount);
        next.setQueueRank(inheritedRank);
        next.setDepositExpireTime(LocalDateTime.now().plusSeconds(depositTimeoutSeconds));
        next.setFundStatus(FundStatusEnum.WAIT_DEPOSIT.getCode());
        next.setPhysicalStatus(PhysicalStatusEnum.PRESALE_NOT_SHIPPED.getCode());

        claimItemMapper.insert(next);
        return next;
    }
}
