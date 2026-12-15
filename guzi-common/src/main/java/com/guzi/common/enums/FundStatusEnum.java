package com.guzi.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 【轨道一】认领明细资金状态枚举（与物理状态彻底解耦）
 */
@Getter
@AllArgsConstructor
public enum FundStatusEnum {

    WAIT_DEPOSIT(0, "待付定金"),
    DEPOSIT_PAID(1, "已付定金(待补尾款)"),
    FULLY_PAID(2, "货款已结清"),
    TIMEOUT_RELEASED(3, "超时释放"),
    REFUNDED(4, "已退款");

    private final Integer code;
    private final String desc;
}
