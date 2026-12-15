package com.guzi.pojo.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 团长工作台经营数据看板 VO（直接适配前端 ECharts 图表格式）
 */
@Data
@Builder
@Schema(description = "团长工作台经营数据看板")
public class DashboardVO {

    @Schema(description = "正在排表中的拼团池数量")
    private Long openingPoolCount;

    @Schema(description = "已成团的拼团池数量")
    private Long succeededPoolCount;

    @Schema(description = "待团长打包发货的合箱包裹数")
    private Long waitPackParcelCount;

    @Schema(description = "注册买家总数")
    private Long totalBuyerCount;

    @Schema(description = "累计有效收款总额（定金+尾款+补邮，单位：元）")
    private BigDecimal totalIncomeAmount;

    @Schema(description = "累计流团退款总额（单位：元）")
    private BigDecimal totalRefundAmount;

    @Schema(description = "ECharts 柱状图 X 轴：热门角色 Top10 名称列表")
    private List<String> topRoleNames;

    @Schema(description = "ECharts 柱状图 Y 轴：热门角色 Top10 认领件数列表（与名称一一对齐）")
    private List<Long> topRoleCounts;
}
