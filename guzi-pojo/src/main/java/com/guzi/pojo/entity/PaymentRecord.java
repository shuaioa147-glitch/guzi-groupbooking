package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 统一资金流水表实体，对应 payment_record 表
 * 注意：财务流水表严禁逻辑删除，只增不删，便于日后财务对账和幂等校验。
 */
@Data
@TableName("payment_record")
public class PaymentRecord implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 唯一流水号（防回调重复入账的幂等键）
     */
    private String payNo;

    private Long userId;

    /**
     * 资金类型：DEPOSIT / BALANCE / SHIPPING / REFUND
     */
    private String bizType;

    /**
     * 关联业务 ID（定金/尾款/退款关联 claim_item.id；补邮关联 shipping_parcel.id）
     */
    private Long bizId;

    private BigDecimal amount;

    /**
     * 0待支付 1已成功 2已关闭
     */
    private Integer payStatus;

    private LocalDateTime payTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
