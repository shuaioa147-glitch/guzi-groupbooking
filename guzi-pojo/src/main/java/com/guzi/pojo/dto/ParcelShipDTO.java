package com.guzi.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 团长打包发货录入快递单号入参 DTO
 */
@Data
@Schema(description = "团长发货参数")
public class ParcelShipDTO {

    @NotBlank(message = "快递公司不能为空")
    @Schema(description = "快递公司", example = "顺丰速运")
    private String expressCompany;

    @NotBlank(message = "快递单号不能为空")
    @Schema(description = "快递单号", example = "SF102938475611")
    private String trackingNo;
}
