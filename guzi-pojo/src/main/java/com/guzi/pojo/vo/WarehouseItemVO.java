package com.guzi.pojo.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 买家“个人云储物柜”单件谷子视图
 * 明确标注该件已到货的谷子是否允许勾选合箱（唯一交汇点校验展示）
 */
@Data
@Builder
@Schema(description = "个人云储物柜谷子项")
public class WarehouseItemVO {

    private Long claimItemId;
    private String claimNo;
    private Long poolId;
    private String poolTitle;
    private String roleName;
    private String roleImage;
    private BigDecimal unitPrice;
    private BigDecimal balanceAmount;
    private Integer fundStatus;
    private Integer physicalStatus;

    @Schema(description = "是否允许勾选合箱（仅 fundStatus=2 且 physicalStatus=2 为 true）")
    private Boolean canMerge;

    @Schema(description = "状态说明（如：可合箱发货 / 货已到仓，需先补齐尾款 xx 元）")
    private String tip;
}
