package com.guzi.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 团长单独调整某个角色价格的入参 DTO（高敏操作，触发 @AuditLog 留痕 + 整盒防亏本重算）
 */
@Data
@Schema(description = "角色调价参数")
public class RolePriceUpdateDTO {

    @NotNull(message = "角色SKU ID不能为空")
    @Schema(description = "角色SKU ID", example = "1")
    private Long skuId;

    @NotNull(message = "新单价不能为空")
    @DecimalMin(value = "0.01", message = "角色单价必须大于 0")
    @Schema(description = "调整后的新单价", example = "75.00")
    private BigDecimal newPrice;
}
