package com.guzi.aspect;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 团长高敏操作审计日志注解（现代 AOP 实战）
 * 用法：直接贴在团长的“发布开团、调整角色价格、强制成团、流团”等方法上，
 * 切面会自动把“谁、在什么时候、对哪个业务ID、传了什么参数”写入 audit_log 表。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminAuditLog {

    /**
     * 操作类型标识，如：PUBLISH_POOL / UPDATE_PRICE / CONFIRM_POOL / ABORT_POOL
     */
    String actionType();
}
