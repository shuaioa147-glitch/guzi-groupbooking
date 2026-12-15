package com.guzi.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 密码加密工具类（使用现代标准的 BCrypt 算法，彻底替代不安全的 MD5）
 * 面试常问：为什么 BCrypt 比 MD5 安全？
 * 答：1. BCrypt 每次加密都会自动生成随机盐(Salt)，哪怕两个人都设密码 "123456"，数据库存的密文也完全不同，彩虹表无法破解；
 *    2. BCrypt 故意把计算速度设计得较慢（可调强度），极大提高了黑客暴力破解的成本。
 */
public class PasswordUtil {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    private PasswordUtil() {}

    /**
     * 明文密码 -> BCrypt 密文
     */
    public static String encode(String rawPassword) {
        return ENCODER.encode(rawPassword);
    }

    /**
     * 校验明文密码与数据库里的 BCrypt 密文是否匹配
     */
    public static boolean matches(String rawPassword, String encodedPassword) {
        return ENCODER.matches(rawPassword, encodedPassword);
    }
}
