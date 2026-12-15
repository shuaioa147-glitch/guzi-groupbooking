package com.guzi.aspect;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 防重复提交自定义注解（现代 AOP + Redis SETNX 实战）
 * 用法：贴在“申请合箱”“提交支付”等关键写接口上，
 * 在指定秒数内拦截同一用户对同一接口的重复连点，防止生成重复包裹单。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RepeatSubmit {

    /**
     * 锁定秒数（默认 5 秒内禁止重复点击）
     */
    int lockSeconds() default 5;

    /**
     * 拦截提示文案
     */
    String message() default "操作过于频繁，请勿重复点击";
}
