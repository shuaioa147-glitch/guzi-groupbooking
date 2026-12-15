package com.guzi.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * IP分类新增/修改入参
 */
@Data
@Schema(description = "IP分类保存参数")
public class IpCategorySaveDTO {

    @NotBlank(message = "IP分类名称不能为空")
    @Schema(description = "IP名称", example = "排球少年")
    private String name;

    @Schema(description = "排序权重（数字越小越靠前）", example = "1")
    private Integer sort = 0;

    @Schema(description = "状态：1启用 0停用", example = "1")
    private Integer status = 1;
}
