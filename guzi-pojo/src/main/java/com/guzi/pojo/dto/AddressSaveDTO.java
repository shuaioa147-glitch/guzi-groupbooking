package com.guzi.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 新增/修改收货地址入参 DTO
 */
@Data
@Schema(description = "收货地址保存参数")
public class AddressSaveDTO {

    @NotBlank(message = "收件人姓名不能为空")
    @Schema(description = "收件人姓名", example = "王小明")
    private String receiverName;

    @NotBlank(message = "收件人手机号不能为空")
    @Schema(description = "收件人手机号", example = "13800138000")
    private String receiverPhone;

    @NotBlank(message = "省份不能为空")
    @Schema(description = "省", example = "上海市")
    private String province;

    @NotBlank(message = "城市不能为空")
    @Schema(description = "市", example = "上海市")
    private String city;

    @NotBlank(message = "区县不能为空")
    @Schema(description = "区", example = "徐汇区")
    private String district;

    @NotBlank(message = "详细地址不能为空")
    @Schema(description = "详细地址", example = "漕河泾开发区XX路88号")
    private String detailAddress;

    @Schema(description = "是否设为默认地址：1是 0否", example = "1")
    private Integer isDefault = 0;
}
