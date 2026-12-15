package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guzi.aspect.AdminAuditLog;
import com.guzi.common.constant.RedisKeyConstant;
import com.guzi.common.enums.FundStatusEnum;
import com.guzi.common.enums.PayBizTypeEnum;
import com.guzi.common.enums.PhysicalStatusEnum;
import com.guzi.common.enums.PoolStatusEnum;
import com.guzi.common.exception.BusinessException;
import com.guzi.mapper.ClaimItemMapper;
import com.guzi.mapper.GroupPoolMapper;
import com.guzi.mapper.RoleSkuMapper;
import com.guzi.pojo.entity.ClaimItem;
import com.guzi.pojo.entity.GroupPool;
import com.guzi.pojo.entity.RoleSku;
import com.guzi.pojo.vo.BatchArriveResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

/**
 * 团长端（B 端）成团锁单、流团退款与批次到货入库服务
 * 所有高敏资金/状态变更操作均贴上 @AdminAuditLog 自动记录审计日志！
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PoolFulfillmentAdminService {

    private final GroupPoolMapper groupPoolMapper;
    private final RoleSkuMapper roleSkuMapper;
    private final ClaimItemMapper claimItemMapper;
    private final PaymentService paymentService;
    private final GroupPoolService groupPoolService;
    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 1. 团长确认成团锁单（排表中 2 -> 已成团 3）
     * 校验有效认领总金额是否达到成团阈值（boxCost * minSuccessRate），也支持团长传 force=true 强制自吃余量成团。
     */
    @AdminAuditLog(actionType = "CONFIRM_POOL")
    @Transactional(rollbackFor = Exception.class)
    public void confirmPool(Long poolId, boolean force) {
        GroupPool pool = getPoolOrThrow(poolId);
        if (!PoolStatusEnum.OPENING.getCode().equals(pool.getPoolStatus())) {
            throw new BusinessException("只有[排表中]的拼团池才能执行成团锁单");
        }

        // 统计所有已付定金(1)或已结清(2)的有效认领总成交额
        List<ClaimItem> paidItems = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getPoolId, poolId)
                        .in(ClaimItem::getFundStatus, Arrays.asList(
                                FundStatusEnum.DEPOSIT_PAID.getCode(),
                                FundStatusEnum.FULLY_PAID.getCode()
                        ))
        );

        BigDecimal validTotal = paidItems.stream()
                .map(ClaimItem::getUnitPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal thresholdAmount = pool.getBoxCost().multiply(pool.getMinSuccessRate());

        if (!force && validTotal.compareTo(thresholdAmount) < 0) {
            throw new BusinessException(
                    "尚未达到成团阈值：当前已付定金认领总额 " + validTotal
                            + " 元，低于成团线 " + thresholdAmount + " 元（如团长愿自吃余量，可传 force=true 强制成团）"
            );
        }

        GroupPool toUpdate = new GroupPool();
        toUpdate.setId(poolId);
        toUpdate.setPoolStatus(PoolStatusEnum.SUCCEEDED.getCode());
        groupPoolMapper.updateById(toUpdate);

        groupPoolService.evictPoolCache(poolId);
        log.info("拼团池已成团锁单: poolId={}, validTotal={}, force={}", poolId, validTotal, force);
    }

    /**
     * 2. 团长操作流团（排表中 2 -> 已流团 4）并自动批量退还所有已付定金/货款
     */
    @AdminAuditLog(actionType = "ABORT_POOL")
    @Transactional(rollbackFor = Exception.class)
    public int abortPoolAndRefund(Long poolId) {
        GroupPool pool = getPoolOrThrow(poolId);
        if (!PoolStatusEnum.OPENING.getCode().equals(pool.getPoolStatus())) {
            throw new BusinessException("只有[排表中]的拼团池才能执行流团退款");
        }

        // 1. 池状态改为已流团(4)
        GroupPool toUpdate = new GroupPool();
        toUpdate.setId(poolId);
        toUpdate.setPoolStatus(PoolStatusEnum.ABORTED.getCode());
        groupPoolMapper.updateById(toUpdate);

        // 2. 查出所有已付定金(1)或货款已结清(2)的明细，逐条退款并写 REFUND 流水
        List<ClaimItem> paidItems = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getPoolId, poolId)
                        .in(ClaimItem::getFundStatus, Arrays.asList(
                                FundStatusEnum.DEPOSIT_PAID.getCode(),
                                FundStatusEnum.FULLY_PAID.getCode()
                        ))
        );

        for (ClaimItem item : paidItems) {
            // 计算应退金额：已结清退全款，仅付定金退定金
            BigDecimal refundAmount = FundStatusEnum.FULLY_PAID.getCode().equals(item.getFundStatus())
                    ? item.getUnitPrice()
                    : item.getDepositAmount();

            claimItemMapper.update(null,
                    new LambdaUpdateWrapper<ClaimItem>()
                            .eq(ClaimItem::getId, item.getId())
                            .set(ClaimItem::getFundStatus, FundStatusEnum.REFUNDED.getCode())
            );
            paymentService.recordPayment(item.getUserId(), PayBizTypeEnum.REFUND.getCode(), item.getId(), refundAmount);
        }

        // 3. 把尚未支付定金(0)的明细统一关闭为超时释放(3)
        claimItemMapper.update(null,
                new LambdaUpdateWrapper<ClaimItem>()
                        .eq(ClaimItem::getPoolId, poolId)
                        .eq(ClaimItem::getFundStatus, FundStatusEnum.WAIT_DEPOSIT.getCode())
                        .set(ClaimItem::getFundStatus, FundStatusEnum.TIMEOUT_RELEASED.getCode())
        );

        // 4. 清理商品池缓存及各角色排表 ZSET 队列
        groupPoolService.evictPoolCache(poolId);
        List<RoleSku> skus = roleSkuMapper.selectList(
                new LambdaQueryWrapper<RoleSku>().eq(RoleSku::getPoolId, poolId)
        );
        for (RoleSku sku : skus) {
            stringRedisTemplate.delete(RedisKeyConstant.SKU_QUEUE_PREFIX + sku.getId());
        }
        return paidItems.size();
    }

    /**
     * 3. 团长批次到货一键入库（物理轨核心：推进 physical_status -> 2 已到团长仓，绝不动资金轨！）
     * 支持按整团入库（skuId 传 null），也支持分角色分批到货入库（传具体 skuId）。
     */
    @AdminAuditLog(actionType = "BATCH_ARRIVE")
    @Transactional(rollbackFor = Exception.class)
    public BatchArriveResultVO batchArriveToWarehouse(Long poolId, Long skuId) {
        GroupPool pool = getPoolOrThrow(poolId);
        if (!PoolStatusEnum.SUCCEEDED.getCode().equals(pool.getPoolStatus())) {
            throw new BusinessException("只有[已成团]的拼团池才能操作到货入库");
        }

        // 查出所有有效认领（已付定金1 或 货款已结清2）且物理状态仍在入库前(<2)的明细
        List<ClaimItem> toArriveItems = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getPoolId, poolId)
                        .eq(skuId != null, ClaimItem::getSkuId, skuId)
                        .in(ClaimItem::getFundStatus, Arrays.asList(
                                FundStatusEnum.DEPOSIT_PAID.getCode(),
                                FundStatusEnum.FULLY_PAID.getCode()
                        ))
                        .lt(ClaimItem::getPhysicalStatus, PhysicalStatusEnum.IN_WAREHOUSE.getCode())
        );

        if (toArriveItems.isEmpty()) {
            throw new BusinessException("没有符合入库条件的有效认领明细（可能已全部入库或尚无已付定金订单）");
        }

        // 批量推进【物理轨】到 2(已到团长仓)，【资金轨】原封不动！
        List<Long> ids = toArriveItems.stream().map(ClaimItem::getId).toList();
        claimItemMapper.update(null,
                new LambdaUpdateWrapper<ClaimItem>()
                        .in(ClaimItem::getId, ids)
                        .set(ClaimItem::getPhysicalStatus, PhysicalStatusEnum.IN_WAREHOUSE.getCode())
        );

        int readyForMerge = (int) toArriveItems.stream()
                .filter(i -> FundStatusEnum.FULLY_PAID.getCode().equals(i.getFundStatus()))
                .count();
        int waitBalance = toArriveItems.size() - readyForMerge;

        return BatchArriveResultVO.builder()
                .poolId(poolId)
                .arrivedCount(toArriveItems.size())
                .readyForMergeCount(readyForMerge)
                .waitBalanceCount(waitBalance)
                .build();
    }

    private GroupPool getPoolOrThrow(Long poolId) {
        GroupPool pool = groupPoolMapper.selectById(poolId);
        if (pool == null) {
            throw new BusinessException("拼团商品池不存在");
        }
        return pool;
    }
}
