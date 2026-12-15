package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guzi.auth.StpBuyerUtil;
import com.guzi.common.enums.FundStatusEnum;
import com.guzi.common.enums.PayBizTypeEnum;
import com.guzi.common.exception.BusinessException;
import com.guzi.mapper.ClaimItemMapper;
import com.guzi.mapper.PaymentRecordMapper;
import com.guzi.pojo.entity.ClaimItem;
import com.guzi.pojo.entity.PaymentRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * 两段式资金流核心服务（定金支付 + 尾款补齐 + 资金流水）
 * 核心设计：
 * 1. 只推进【资金轨 fund_status】，绝不触碰【物理轨 physical_status】，实现双轨彻底解耦；
 * 2. 全部采用数据库条件更新（WHERE id = ? AND fund_status = ?），天然防重复点击、防与超时释放并发撞车；
 * 3. 个人项目无微信商户号时，用本模拟支付接口完整跑通状态机与财务流水落库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final ClaimItemMapper claimItemMapper;
    private final PaymentRecordMapper paymentRecordMapper;

    /**
     * 阶段一：买家支付定金（待付定金 0 -> 已付定金 1；若是全款团尾款为 0，则直达货款已结清 2）
     */
    @Transactional(rollbackFor = Exception.class)
    public PaymentRecord payDeposit(Long claimItemId) {
        Long userId = StpBuyerUtil.getLoginId();
        ClaimItem item = getMyClaimOrThrow(claimItemId, userId);

        if (!FundStatusEnum.WAIT_DEPOSIT.getCode().equals(item.getFundStatus())) {
            throw new BusinessException("当前认领明细不是[待付定金]状态，无法重复支付定金");
        }

        // 若尾款为 0（全款团），付完定金即视为“货款已结清(2)”，否则推进到“已付定金(1)”
        Integer nextFundStatus = item.getBalanceAmount().compareTo(BigDecimal.ZERO) == 0
                ? FundStatusEnum.FULLY_PAID.getCode()
                : FundStatusEnum.DEPOSIT_PAID.getCode();

        // 关键并发防护：数据库条件更新，保证只有 fund_status 仍为 0 时才能更新成功
        // （当板块七接入超时释放时，若同一毫秒超时任务已将其改为 3，这里 updated==0 会直接拦截！）
        int updated = claimItemMapper.update(null,
                new LambdaUpdateWrapper<ClaimItem>()
                        .eq(ClaimItem::getId, claimItemId)
                        .eq(ClaimItem::getUserId, userId)
                        .eq(ClaimItem::getFundStatus, FundStatusEnum.WAIT_DEPOSIT.getCode())
                        .set(ClaimItem::getFundStatus, nextFundStatus)
        );
        if (updated == 0) {
            throw new BusinessException("支付失败：该定金单已被支付或已超时释放");
        }

        // 记录定金支付流水
        return recordPayment(userId, PayBizTypeEnum.DEPOSIT.getCode(), claimItemId, item.getDepositAmount());
    }

    /**
     * 阶段二：买家补齐尾款（已付定金 1 -> 货款已结清 2）
     */
    @Transactional(rollbackFor = Exception.class)
    public PaymentRecord payBalance(Long claimItemId) {
        Long userId = StpBuyerUtil.getLoginId();
        ClaimItem item = getMyClaimOrThrow(claimItemId, userId);

        if (!FundStatusEnum.DEPOSIT_PAID.getCode().equals(item.getFundStatus())) {
            throw new BusinessException("当前认领明细不是[已付定金待补尾款]状态，无需补尾款");
        }

        int updated = claimItemMapper.update(null,
                new LambdaUpdateWrapper<ClaimItem>()
                        .eq(ClaimItem::getId, claimItemId)
                        .eq(ClaimItem::getUserId, userId)
                        .eq(ClaimItem::getFundStatus, FundStatusEnum.DEPOSIT_PAID.getCode())
                        .set(ClaimItem::getFundStatus, FundStatusEnum.FULLY_PAID.getCode())
        );
        if (updated == 0) {
            throw new BusinessException("补尾款失败：请勿重复支付");
        }

        // 记录尾款支付流水
        return recordPayment(userId, PayBizTypeEnum.BALANCE.getCode(), claimItemId, item.getBalanceAmount());
    }

    /**
     * 查询当前登录买家的全部资金流水（定金、尾款、补邮、退款）
     */
    public List<PaymentRecord> listMyPaymentRecords() {
        Long userId = StpBuyerUtil.getLoginId();
        return paymentRecordMapper.selectList(
                new LambdaQueryWrapper<PaymentRecord>()
                        .eq(PaymentRecord::getUserId, userId)
                        .orderByDesc(PaymentRecord::getCreateTime)
        );
    }

    /**
     * 公共落库资金流水方法（供定金、尾款、板块六补邮、流团退款复用）
     */
    public PaymentRecord recordPayment(Long userId, String bizType, Long bizId, BigDecimal amount) {
        LocalDateTime now = LocalDateTime.now();
        PaymentRecord record = new PaymentRecord();
        record.setPayNo("PAY" + System.currentTimeMillis() + (100 + new Random().nextInt(900)));
        record.setUserId(userId);
        record.setBizType(bizType);
        record.setBizId(bizId);
        record.setAmount(amount);
        record.setPayStatus(1); // 1 已成功
        record.setPayTime(now);
        record.setCreateTime(now);
        record.setUpdateTime(now);
        paymentRecordMapper.insert(record);
        return record;
    }

    private ClaimItem getMyClaimOrThrow(Long claimItemId, Long userId) {
        ClaimItem item = claimItemMapper.selectOne(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getId, claimItemId)
                        .eq(ClaimItem::getUserId, userId)
        );
        if (item == null) {
            throw new BusinessException("认领明细不存在或无权操作");
        }
        return item;
    }
}
