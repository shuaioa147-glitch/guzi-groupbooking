package com.guzi.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 买家勾选多件已到货谷子发起合箱发货的入参 DTO
 */
@Data
@Schema(description = "申请合箱发货参数")
public class ParcelCreateDTO {

    @NotEmpty(message = "请至少勾选 1 件已到货且已结清货款的谷子")
    @Schema(description = "勾选要合箱的认领明细 ID 列表（可跨团跨月）", example = "[1, 2]")
    private List<Long> claimItemIds;

    @NotNull(message = "请选择本次收货地址ID")
    @Schema(description = "从地址簿中选择的当下收货地址 ID", example = "1")
    private Long addressId;
}
