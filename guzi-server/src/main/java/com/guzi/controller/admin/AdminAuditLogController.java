package com.guzi.controller.admin;

import com.guzi.common.result.PageResult;
import com.guzi.common.result.Result;
import com.guzi.pojo.entity.AuditLog;
import com.guzi.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 团长端：敏感操作审计日志查询接口
 */
@Tag(name = "07-团长端审计日志（B端AOP留痕）")
@RestController
@RequestMapping("/admin/audit-log")
@RequiredArgsConstructor
public class AdminAuditLogController {

    private final AuditLogService auditLogService;

    @Operation(summary = "分页查询团长敏感操作审计日志")
    @GetMapping("/page")
    public Result<PageResult<AuditLog>> page(
            @Parameter(description = "当前页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "操作类型（可选，如 PUBLISH_POOL / UPDATE_PRICE）") @RequestParam(required = false) String actionType) {
        return Result.success(auditLogService.pageQuery(pageNum, pageSize, actionType));
    }
}
