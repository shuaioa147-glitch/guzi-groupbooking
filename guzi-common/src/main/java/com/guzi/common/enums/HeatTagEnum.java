package com.guzi.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 角色热度标签枚举（用于热捆冷配比校验）
 */
@Getter
@AllArgsConstructor
public enum HeatTagEnum {

    HOT("HOT", "热门角色"),
    NORMAL("NORMAL", "平角"),
    COLD("COLD", "冷门角色");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        for (HeatTagEnum value : values()) {
            if (value.code.equals(code)) {
                return true;
            }
        }
        return false;
    }
}
