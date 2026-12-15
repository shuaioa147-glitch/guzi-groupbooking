package com.guzi.pojo.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 团长一键到货入库结果反馈视图
 */
@Data
@Builder
@Schema(description = "批次到货入库结果")
public class BatchArriveResultVO {

    @Schema(description = "拼团池ID")
    private Long poolId;

    @Schema(description = "本次成功入库的总件数")
    private Integer arrivedCount;

    @Schema(description = "其中：货款已结清、买家可直接申请合箱的件数")
    private Integer readyForMergeCount;

    @Schema(description = "其中：仅付定金、仍需提醒买家补齐尾款的件数")
    private Integer waitBalanceCount;
}
