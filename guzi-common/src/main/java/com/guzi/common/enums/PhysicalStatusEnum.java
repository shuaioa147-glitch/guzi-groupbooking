package com.guzi.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 【轨道二】认领明细物理状态枚举（与资金状态彻底解耦）
 */
@Getter
@AllArgsConstructor
public enum PhysicalStatusEnum {

    PRESALE_NOT_SHIPPED(0, "预售未发"),
    IN_TRANSIT(1, "国际转运中"),
    IN_WAREHOUSE(2, "已到团长仓"),
    PACKED_WAIT_SHIP(3, "已合箱待发"),
    SHIPPED(4, "已发货"),
    SIGNED(5, "已签收");

    private final Integer code;
    private final String desc;
}
