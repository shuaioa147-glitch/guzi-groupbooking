package com.guzi.controller.user;

import com.guzi.common.result.Result;
import com.guzi.pojo.dto.AddressSaveDTO;
import com.guzi.pojo.entity.BuyerAddress;
import com.guzi.service.BuyerAddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 买家收货地址簿接口（合箱发货时使用）
 */
@Tag(name = "03-买家收货地址簿（C端）")
@RestController
@RequestMapping("/user/address")
@RequiredArgsConstructor
public class BuyerAddressController {

    private final BuyerAddressService buyerAddressService;

    @Operation(summary = "新增收货地址")
    @PostMapping
    public Result<Long> add(@Valid @RequestBody AddressSaveDTO dto) {
        return Result.success(buyerAddressService.addAddress(dto));
    }

    @Operation(summary = "查询我的收货地址列表")
    @GetMapping("/list")
    public Result<List<BuyerAddress>> list() {
        return Result.success(buyerAddressService.listMyAddresses());
    }

    @Operation(summary = "设为默认收货地址")
    @PutMapping("/{id}/default")
    public Result<Void> setDefault(@PathVariable Long id) {
        buyerAddressService.setDefaultAddress(id);
        return Result.success();
    }

    @Operation(summary = "删除收货地址（逻辑删除）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        buyerAddressService.deleteAddress(id);
        return Result.success();
    }
}
