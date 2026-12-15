package com.guzi.auth;

import cn.dev33.satoken.jwt.StpLogicJwtForSimple;
import cn.dev33.satoken.stp.StpLogic;

/**
 * 团长端（B 端）专用鉴权工具类
 * 为什么不能和买家端共用默认的 StpUtil？
 * 因为 admin_leader 和 buyer_user 是两张不同的表，ID 都是从 1 开始自增的！
 * 如果共用同一套登录体系，买家 ID=1 拿着自己的 Token 就能直接调用团长接口，发生严重越权！
 * 这里指定 loginType = "leader"，并绑定 StpLogicJwtForSimple，使团长端拥有独立的 JWT 签发与校验空间。
 */
public class StpLeaderUtil {

    private StpLeaderUtil() {}

    public static final String TYPE = "leader";

    /**
     * 团长端独立的 Sa-Token JWT 逻辑对象
     */
    public static final StpLogic STP_LOGIC = new StpLogicJwtForSimple(TYPE);

    public static void login(Long leaderId) {
        STP_LOGIC.login(leaderId);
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
