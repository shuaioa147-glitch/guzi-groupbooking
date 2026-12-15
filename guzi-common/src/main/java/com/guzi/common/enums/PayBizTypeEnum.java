package com.guzi.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 统一资金流水业务类型枚举
 */
@Getter
@AllArgsConstructor
public enum PayBizTypeEnum {

    DEPOSIT("DEPOSIT", "支付定金"),
    BALANCE("BALANCE", "补齐尾款"),
    SHIPPING("SHIPPING", "合箱补邮"),
    REFUND("REFUND", "流团/取消退款");

    private final String code;
    private final String desc;
}
