package com.guzi.handler;

import cn.dev33.satoken.exception.NotLoginException;
import com.guzi.common.constant.MessageConstant;
import com.guzi.common.exception.BusinessException;
import com.guzi.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 全局异常处理器
 * 底层逻辑：通过 Spring AOP 的异常通知机制，拦截所有 Controller 抛出的异常。
 * 好处：业务代码里不需要写一堆 try-catch，直接 throw 异常，这里统一接住并转换成规范的 Result JSON 返回给前端。
 */
@Slf4j
@RestControllerAdvice(basePackages = "com.guzi.controller")
public class GlobalExceptionHandler {

    /**
     * 1. 捕获 Sa-Token 未登录/Token过期异常（统一返回 401 状态码）
     */
    @ExceptionHandler(NotLoginException.class)
    public Result<Void> handleNotLoginException(NotLoginException ex) {
        log.warn("未登录拦截: type={}, message={}", ex.getType(), ex.getMessage());
        return Result.error(401, MessageConstant.UNAUTHORIZED);
    }

    /**
     * 2. 捕获我们主动抛出的业务异常（如：定价低于成本、热捆冷未满足）
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException ex) {
        log.warn("业务校验拦截: code={}, msg={}", ex.getCode(), ex.getMessage());
        return Result.error(ex.getCode(), ex.getMessage());
    }

    /**
     * 2. 捕获 @Valid 参数校验失败异常（如：前端没传标题、价格填了负数）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidException(MethodArgumentNotValidException ex) {
        String errorMsg = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("参数校验失败: {}", errorMsg);
        return Result.error(400, errorMsg.isEmpty() ? MessageConstant.PARAM_ERROR : errorMsg);
    }

    /**
     * 3. 兜底捕获所有未知系统异常（如空指针、数据库断连），绝不把难懂的报错堆栈直接暴露给前端
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception ex) {
        log.error("系统未知异常: ", ex);
        return Result.error(500, MessageConstant.SYSTEM_ERROR);
    }
}
