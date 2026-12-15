package com.guzi.controller.user;

import com.guzi.common.result.Result;
import com.guzi.pojo.entity.PaymentRecord;
import com.guzi.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 买家端（C 端）：两段式模拟支付与资金流水接口
 */
@Tag(name = "10-买家端两段式支付与资金流水（C端）")
@RestController
@RequestMapping("/user/pay")
@RequiredArgsConstructor
public class BuyerPaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "1. 模拟支付定金（资金轨：0待付定金 -> 1已付定金 / 全款直达2）")
    @PostMapping("/deposit/{claimItemId}")
    public Result<PaymentRecord> payDeposit(@PathVariable Long claimItemId) {
        return Result.success(paymentService.payDeposit(claimItemId));
    }

    @Operation(summary = "2. 模拟补齐尾款（资金轨：1已付定金 -> 2货款已结清）")
    @PostMapping("/balance/{claimItemId}")
    public Result<PaymentRecord> payBalance(@PathVariable Long claimItemId) {
        return Result.success(paymentService.payBalance(claimItemId));
    }

    @Operation(summary = "3. 查询我的资金流水记录（定金/尾款/补邮/退款）")
    @GetMapping("/records")
    public Result<List<PaymentRecord>> myRecords() {
        return Result.success(paymentService.listMyPaymentRecords());
    }
}
