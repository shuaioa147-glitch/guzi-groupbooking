package com.guzi.auth;

import cn.dev33.satoken.jwt.StpLogicJwtForSimple;
import cn.dev33.satoken.stp.StpLogic;

/**
 * 买家端（C 端）专用鉴权工具类
 * 指定 loginType = "buyer"，与团长端(leader)彻底物理隔离，哪怕两边 ID 都是 1 也绝不串号。
 */
public class StpBuyerUtil {

    private StpBuyerUtil() {}

    public static final String TYPE = "buyer";

    /**
     * 买家端独立的 Sa-Token JWT 逻辑对象
     */
    public static final StpLogic STP_LOGIC = new StpLogicJwtForSimple(TYPE);

    public static void login(Long buyerId) {
        STP_LOGIC.login(buyerId);
    }

    public static void logout() {
        STP_LOGIC.logout();
    }

    public static void checkLogin() {
        STP_LOGIC.checkLogin();
    }

    public static boolean isLogin() {
        return STP_LOGIC.isLogin();
    }

    public static Long getLoginId() {
        return STP_LOGIC.getLoginIdAsLong();
    }

    public static String getTokenName() {
        return STP_LOGIC.getTokenName();
    }

    public static String getTokenValue() {
        return STP_LOGIC.getTokenValue();
    }
}
