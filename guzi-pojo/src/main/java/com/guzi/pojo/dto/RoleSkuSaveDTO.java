package com.guzi.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 角色 SKU 入参（作为拼团商品池的子项一起提交）
 */
@Data
@Schema(description = "角色SKU配置参数")
public class RoleSkuSaveDTO {

    @NotBlank(message = "角色名称不能为空")
    @Schema(description = "角色名称", example = "五条悟")
    private String roleName;

    @Schema(description = "角色柄图URL", example = "http://localhost:9000/guzi-images/demo.png")
    private String roleImage;

    @NotBlank(message = "热度标签不能为空")
    @Schema(description = "热度标签：HOT / NORMAL / COLD", example = "HOT")
    private String heatTag;

    @NotNull(message = "角色单价不能为空")
    @DecimalMin(value = "0.01", message = "角色单价必须大于 0")
    @Schema(description = "调价后单价", example = "70.00")
    private BigDecimal price;

    @NotNull(message = "总坑位数不能为空")
    @Min(value = 1, message = "总坑位数至少为 1")
    @Schema(description = "总坑位数", example = "2")
    private Integer totalSlots;
}
