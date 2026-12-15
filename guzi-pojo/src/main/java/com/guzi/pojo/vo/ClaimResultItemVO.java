package com.guzi.pojo.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 单个角色抢坑排表结果返回视图
 */
@Data
@Builder
@Schema(description = "角色抢坑排表结果")
public class ClaimResultItemVO {

    @Schema(description = "角色 SKU ID")
    private Long skuId;

    @Schema(description = "角色名称")
    private String roleName;

    @Schema(description = "排表结果：LOCKED(抢到正式坑位) / WAITLIST(进入候补队列)")
    private String resultType;

    @Schema(description = "当前排表顺位（从 1 开始）")
    private Integer queueRank;

    @Schema(description = "认领单号（仅正式坑位生成）")
    private String claimNo;

    @Schema(description = "应付定金（仅正式坑位生成）")
    private BigDecimal depositAmount;

    @Schema(description = "定金支付截止时间（15分钟内未付自动释放给候补）")
    private LocalDateTime depositExpireTime;

    @Schema(description = "友好提示文案")
    private String message;
}
