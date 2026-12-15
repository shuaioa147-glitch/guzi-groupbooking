package com.guzi.controller.admin;

import com.guzi.common.result.Result;
import com.guzi.pojo.dto.ParcelShipDTO;
import com.guzi.pojo.vo.ParcelDetailVO;
import com.guzi.service.ParcelFulfillmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 团长端（B 端）：合箱包裹打包与发货管理接口
 */
@Tag(name = "13-团长端合箱打包与发货管理（B端）")
@RestController
@RequestMapping("/admin/parcel")
@RequiredArgsConstructor
public class AdminParcelController {

    private final ParcelFulfillmentService parcelFulfillmentService;

    @Operation(summary = "1. 查询合箱包裹列表（传 parcelStatus=1 查所有待打包发货的箱子）")
    @GetMapping("/list")
    public Result<List<ParcelDetailVO>> list(
            @Parameter(description = "包裹状态（0待付邮费 1待打包 2已发货 3已签收，不传查全部）")
            @RequestParam(required = false) Integer parcelStatus) {
        return Result.success(parcelFulfillmentService.listAdminParcels(parcelStatus));
    }

    @Operation(summary = "2. 录入快递单号确认发货（包裹 -> 2已发货，箱内所有谷子 -> 4已发货 + 写审计日志）")
    @PostMapping("/{parcelId}/ship")
    public Result<Void> ship(@PathVariable Long parcelId,
                             @Valid @RequestBody ParcelShipDTO dto) {
        parcelFulfillmentService.shipParcel(parcelId, dto);
        return Result.success();
    }
}
