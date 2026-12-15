package com.guzi.controller.admin;

import com.guzi.common.result.Result;
import com.guzi.pojo.vo.DashboardVO;
import com.guzi.service.DepositTimeoutService;
import com.guzi.service.ReportExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 团长端（B 端）：FastExcel 双表导出、工作台看板与跑单递补演示接口（板块七压轴）
 */
@Tag(name = "14-团长端报表导出、看板与递补演示（B端压轴）")
@RestController
@RequestMapping("/admin/report")
@RequiredArgsConstructor
public class AdminReportController {

    private final ReportExportService reportExportService;
    private final DepositTimeoutService depositTimeoutService;

    @Operation(summary = "1. 获取工作台经营数据看板（核心指标 + ECharts 热门角色 Top10）")
    @GetMapping("/dashboard")
    public Result<DashboardVO> dashboard() {
        return Result.success(reportExportService.getDashboardStats());
    }

    @Operation(summary = "2. FastExcel 导出《整团财务对账表.xlsx》")
    @GetMapping("/export/pool-reconcile/{poolId}")
    public void exportPoolReconcile(@PathVariable Long poolId, HttpServletResponse response) {
        reportExportService.exportPoolReconcileExcel(poolId, response);
    }

    @Operation(summary = "3. FastExcel 导出《合箱打包配货单.xlsx》")
    @GetMapping("/export/packing-list")
    public void exportPackingList(
            @Parameter(description = "包裹状态（不传导全部，传 1 仅导待打包箱子）")
            @RequestParam(required = false) Integer parcelStatus,
            HttpServletResponse response) {
        reportExportService.exportParcelPackingExcel(parcelStatus, response);
    }

    @Operation(summary = "4. 【答辩/测试快捷按钮】手动立即触发某认领单超时跑单递补（不用苦等15分钟）")
    @PostMapping("/demo/trigger-timeout/{claimItemId}")
    public Result<String> triggerTimeoutDemo(@PathVariable Long claimItemId) {
        return Result.success(depositTimeoutService.handleDepositTimeout(claimItemId));
    }
}
