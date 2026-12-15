package com.guzi.pojo.vo;

import com.guzi.pojo.entity.RoleSku;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 拼团商品池详情返回视图 VO（主表 + 下属角色SKU列表 + 整盒盈亏测算）
 */
@Data
@Schema(description = "拼团商品池详情视图")
public class GroupPoolDetailVO {

    private Long id;
    private Long categoryId;
    private Long leaderId;
    private String title;
    private String coverImage;
    private Integer boxCount;
    private BigDecimal boxCost;
    private BigDecimal depositRate;
    private Integer bindRatio;
    private BigDecimal minSuccessRate;
    private LocalDateTime openTime;
    private LocalDateTime closeTime;
    private String estimatedArrival;
    private Integer poolStatus;

    @Schema(description = "池内所有角色满团预计总销售额")
    private BigDecimal expectedTotalRevenue;

    @Schema(description = "预计盈亏差额（总销售额 - 整盒成本，>=0 即不亏本）")
    private BigDecimal expectedProfit;

    @Schema(description = "名下挂载的全部角色SKU列表")
    private List<RoleSku> skus;
}
