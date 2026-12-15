package com.guzi.controller;

import com.guzi.common.constant.MessageConstant;
import com.guzi.common.exception.BusinessException;
import com.guzi.common.result.Result;
import com.guzi.pojo.vo.HealthVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 板块一验收接口
 * 用来验证：项目能正常启动 + Knife4j文档能打开 + Result统一返回 + 日期/金额格式化 + 全局异常拦截 全部生效。
 */
@Tag(name = "00-系统健康检查（板块一验收）")
@RestController
@RequestMapping("/health")
public class HealthController {

    @Operation(summary = "1. 验证统一返回、日期格式化与 BigDecimal 精度")
    @GetMapping("/ping")
    public Result<HealthVO> ping() {
        HealthVO vo = HealthVO.builder()
                .systemName("谷子拼团排表与合箱履约系统")
                .status("RUNNING")
                .serverTime(LocalDateTime.now())
                .sampleAmount(new BigDecimal("58.50"))
                .build();
        return Result.success(vo);
    }

    @Operation(summary = "2. 验证全局异常拦截器（模拟热捆冷校验失败）")
    @GetMapping("/test-error")
    public Result<Void> testError() {
        // 故意抛出业务异常，观察它是否会被 GlobalExceptionHandler 优雅转成 JSON
        throw new BusinessException(MessageConstant.BIND_RULE_NOT_SATISFIED);
    }
}
