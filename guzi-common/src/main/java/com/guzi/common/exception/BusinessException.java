package com.guzi.common.exception;

import lombok.Getter;

/**
 * 自定义业务异常类
 * 为什么需要它？
 * 写业务校验时（比如“售价之和低于进货成本”），直接 throw new BusinessException("定价低于成本，禁止开团")，
 * 就会自动被 GlobalExceptionHandler 捕获并优雅地转成 Result.error(...) 返回给前端，
 * 同时能触发 Spring 的 @Transactional 事务自动回滚（因为继承了 RuntimeException）。
 */
@Getter
public class BusinessException extends RuntimeException {

    /**
     * 业务错误码（默认 400 表示业务规则不满足）
     */
    private final Integer code;

    public BusinessException(String message) {
        super(message);
        this.code = 400;
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }
}
