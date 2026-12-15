package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 合箱补邮包裹单表实体，对应 shipping_parcel 表
 * 多对一履约核心：1 张包裹单关联多条不同月份、不同拼团池的 claim_item 明细。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("shipping_parcel")
public class ShippingParcel extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String parcelNo;

    private Long userId;

    /**
     * 本箱合并的谷子总件数
     */
    private Integer itemCount;

    /**
     * 国内合并运费（阶梯计费，只付一次）
     */
    private BigDecimal shippingFee;

    /**
     * 收货地址快照（防止买家事后修改地址簿影响历史包裹）
     */
    private String receiverName;
    private String receiverPhone;
    private String fullAddress;

    private String expressCompany;
    private String trackingNo;

    /**
     * 包裹状态：0待付邮费 1待团长打包 2已发货 3已签收
     */
    private Integer parcelStatus;

    private LocalDateTime shipTime;
}
