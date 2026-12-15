package com.guzi.pojo.vo;

import com.guzi.pojo.entity.ClaimItem;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 合箱包裹详情视图（1 张包裹单 + 名下全部跨团谷子明细）
 */
@Data
@Schema(description = "合箱包裹详情视图")
public class ParcelDetailVO {

    private Long id;
    private String parcelNo;
    private Long userId;
    private Integer itemCount;
    private BigDecimal shippingFee;
    private String receiverName;
    private String receiverPhone;
    private String fullAddress;
    private String expressCompany;
    private String trackingNo;
    private Integer parcelStatus;
    private LocalDateTime shipTime;
    private LocalDateTime createTime;

    @Schema(description = "本箱装入的所有谷子明细（可来自不同月份和拼团池）")
    private List<ClaimItem> items;
}
