package com.guzi.controller.admin;

import com.guzi.common.result.Result;
import com.guzi.pojo.vo.BatchArriveResultVO;
import com.guzi.service.PoolFulfillmentAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 团长端（B 端）：成团锁单、流团批量退款与批次到货入库接口
 */
@Tag(name = "11-团长端成团、流团与到货入库（B端）")
@RestController
@RequestMapping("/admin/pool")
@RequiredArgsConstructor
public class AdminPoolOperationController {

    private final PoolFulfillmentAdminService poolFulfillmentAdminService;

    @Operation(summary = "1. 确认成团锁单（校验成团阈值，传 force=true 可团长自吃余量强制成团）")
    @PostMapping("/{poolId}/confirm")
    public Result<Void> confirm(@PathVariable Long poolId,
                                @Parameter(description = "是否强制成团") @RequestParam(defaultValue = "false") boolean force) {
        poolFulfillmentAdminService.confirmPool(poolId, force);
        return Result.success();
    }

    @Operation(summary = "2. 一键流团并自动退还全部已付定金/货款（写 REFUND 流水 + 审计日志）")
    @PostMapping("/{poolId}/abort")
    public Result<String> abort(@PathVariable Long poolId) {
        int refundedCount = poolFulfillmentAdminService.abortPoolAndRefund(poolId);
        return Result.success("已流团，系统自动为 " + refundedCount + " 条已支付明细生成退款流水");
    }

    @Operation(summary = "3. 批次到货一键入库（仅推进物理轨 -> 2已到团长仓，绝不覆盖资金轨）")
    @PostMapping("/{poolId}/arrive")
    public Result<BatchArriveResultVO> batchArrive(
            @PathVariable Long poolId,
            @Parameter(description = "指定单个角色SKU入库（不传则整团全部入库）") @RequestParam(required = false) Long skuId) {
        return Result.success(poolFulfillmentAdminService.batchArriveToWarehouse(poolId, skuId));
    }
}
