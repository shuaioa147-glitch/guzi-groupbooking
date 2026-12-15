package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 买家收货地址簿实体类，对应数据库 buyer_address 表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("buyer_address")
public class BuyerAddress extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String receiverName;

    private String receiverPhone;

    private String province;

    private String city;

    private String district;

    private String detailAddress;

    /**
     * 是否默认地址：1是，0否
     */
    private Integer isDefault;
}
