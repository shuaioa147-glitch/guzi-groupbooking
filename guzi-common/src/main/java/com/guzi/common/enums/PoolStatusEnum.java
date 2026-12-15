package com.guzi.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 拼团商品池生命周期状态枚举
 * 状态流转：草稿(0) -> 预热中(1) / 排表中(2) -> 已成团(3) / 已流团(4) -> 已完结(5)
 */
@Getter
@AllArgsConstructor
public enum PoolStatusEnum {

    DRAFT(0, "草稿"),
    PREHEAT(1, "预热中"),
    OPENING(2, "排表中"),
    SUCCEEDED(3, "已成团"),
    ABORTED(4, "已流团"),
    FINISHED(5, "已完结");

    private final Integer code;
    private final String desc;
}
