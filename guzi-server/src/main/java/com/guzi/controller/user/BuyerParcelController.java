package com.guzi.controller.user;

import com.guzi.aspect.RepeatSubmit;
import com.guzi.common.result.Result;
import com.guzi.pojo.dto.ParcelCreateDTO;
import com.guzi.pojo.entity.PaymentRecord;
import com.guzi.pojo.vo.ParcelDetailVO;
import com.guzi.pojo.vo.WarehouseItemVO;
import com.guzi.service.ParcelFulfillmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 买家端（C 端）：个人云储物柜与多对一合箱履约接口
 */
@Tag(name = "12-买家端个人虚拟仓与合箱履约（C端核心）")
@RestController
@RequestMapping("/user/parcel")
@RequiredArgsConstructor
public class BuyerParcelController {

    private final ParcelFulfillmentService parcelFulfillmentService;

    @Operation(summary = "1. 查看我的个人云储物柜（列出已到团长仓、待合箱的跨团谷子）")
    @GetMapping("/warehouse")
    public Result<List<WarehouseItemVO>> myWarehouse() {
        return Result.success(parcelFulfillmentService.listMyWarehouseItems());
    }

    @Operation(summary = "2. 勾选多件谷子申请合箱（校验双轨交汇红线 + 防重提交锁 + 生成1张包裹单）")
    @RepeatSubmit(lockSeconds = 5, message = "合箱申请提交过于频繁，请 5 秒后再试")
    @PostMapping("/create")
    public Result<ParcelDetailVO> createMergedParcel(@Valid @RequestBody ParcelCreateDTO dto) {
        return Result.success(parcelFulfillmentService.createMergedParcel(dto));
    }

    @Operation(summary = "3. 模拟支付合箱国内邮费（包裹状态：0待付邮费 -> 1待团长打包发货）")
    @PostMapping("/{parcelId}/pay-shipping")
    public Result<PaymentRecord> payShipping(@PathVariable Long parcelId) {
        return Result.success(parcelFulfillmentService.payShippingFee(parcelId));
    }

    @Operation(summary = "4. 查询我的合箱包裹列表（含每个箱子内的跨团明细清单）")
    @GetMapping("/my")
    public Result<List<ParcelDetailVO>> myParcels() {
        return Result.success(parcelFulfillmentService.listMyParcels());
    }

    @Operation(summary = "5. 买家确认收货签收（包裹状态 -> 3已签收，同步更新箱内谷子物理状态 -> 5）")
    @PostMapping("/{parcelId}/sign")
    public Result<Void> sign(@PathVariable Long parcelId) {
        parcelFulfillmentService.signParcel(parcelId);
        return Result.success();
    }
}
