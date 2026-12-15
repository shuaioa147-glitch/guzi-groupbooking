package com.guzi.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 买家提交抢坑排表请求入参
 * 支持一次勾选多个角色 SKU（例如 1 热捆 1 冷组合同时提交）
 */
@Data
@Schema(description = "买家抢坑排表请求参数")
public class ClaimSubmitDTO {

    @NotNull(message = "拼团商品池ID不能为空")
    @Schema(description = "拼团商品池ID", example = "1")
    private Long poolId;

    @NotEmpty(message = "请至少选择 1 个角色 SKU")
    @Schema(description = "本次勾选的角色 SKU ID 列表（如勾选热角+冷角）", example = "[1, 3]")
    private List<Long> skuIds;
}
