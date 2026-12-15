package com.guzi.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 创建拼团商品池入参（整盒容器 + 名下角色 SKU 列表一次性提交）
 */
@Data
@Schema(description = "创建拼团商品池参数")
public class GroupPoolCreateDTO {

    @NotNull(message = "IP分类ID不能为空")
    @Schema(description = "关联IP分类ID", example = "1")
    private Long categoryId;

    @NotBlank(message = "拼团标题不能为空")
    @Schema(description = "拼团标题", example = "2026年6月咒术回战原画徽章整盒拼团")
    private String title;

    @Schema(description = "封面图URL", example = "http://localhost:9000/guzi-images/cover.png")
    private String coverImage;

    @NotNull(message = "开团盒数不能为空")
    @Min(value = 1, message = "开团盒数至少为 1")
    @Schema(description = "开团盒数", example = "2")
    private Integer boxCount;

    @NotNull(message = "进货总成本价不能为空")
    @DecimalMin(value = "0.01", message = "进货总成本价必须大于 0")
    @Schema(description = "进货总成本价（防亏本校验基准）", example = "200.00")
    private BigDecimal boxCost;

    @NotNull(message = "定金比例不能为空")
    @DecimalMin(value = "0.10", message = "定金比例最低 0.10")
    @DecimalMax(value = "1.00", message = "定金比例最高 1.00")
    @Schema(description = "定金比例（0.50=50%，1.00=全款）", example = "0.50")
    private BigDecimal depositRate;

    @NotNull(message = "热捆冷配比不能为空")
    @Min(value = 0, message = "热捆冷配比不能为负数")
    @Schema(description = "热捆冷配比（0不捆绑，1表示1热捆1冷）", example = "1")
    private Integer bindRatio;

    @NotNull(message = "成团阈值比例不能为空")
    @DecimalMin(value = "0.50", message = "成团阈值不能低于 0.50")
    @DecimalMax(value = "1.00", message = "成团阈值不能高于 1.00")
    @Schema(description = "成团阈值比例（如 0.85）", example = "0.85")
    private BigDecimal minSuccessRate;

    @NotNull(message = "开团时间不能为空")
    @Schema(description = "开团抢坑时间", example = "2026-12-15 20:00:00")
    private LocalDateTime openTime;

    @NotNull(message = "截团时间不能为空")
    @Schema(description = "截团时间", example = "2026-12-30 23:59:59")
    private LocalDateTime closeTime;

    @Schema(description = "预计到货月份", example = "2027-03")
    private String estimatedArrival;

    @Valid
    @NotEmpty(message = "至少配置 1 个角色 SKU")
    @Schema(description = "整盒挂载的角色SKU列表")
    private List<RoleSkuSaveDTO> skus;
}
