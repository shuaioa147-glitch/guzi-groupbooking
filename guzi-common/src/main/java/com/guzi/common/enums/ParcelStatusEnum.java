package com.guzi.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 合箱补邮包裹单状态枚举
 * 状态流转：待付邮费(0) -> 待团长打包(1) -> 已发货(2) -> 已签收(3)
 */
@Getter
@AllArgsConstructor
public enum ParcelStatusEnum {

    WAIT_SHIPPING_FEE(0, "待付邮费"),
    WAIT_PACK_SHIP(1, "待团长打包发货"),
    SHIPPED(2, "已发货"),
    SIGNED(3, "已签收");

    private final Integer code;
    private final String desc;
}
