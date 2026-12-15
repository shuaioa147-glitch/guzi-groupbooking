package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 角色 SKU 实体（挂载在拼团商品池下），对应 role_sku 表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("role_sku")
public class RoleSku extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long poolId;

    private String roleName;

    private String roleImage;

    /**
     * 热度标签：HOT / NORMAL / COLD
     */
    private String heatTag;

    /**
     * 调价后单价
     */
    private BigDecimal price;

    /**
     * 总坑位数
     */
    private Integer totalSlots;

    /**
     * 已锁定坑位数
     */
    private Integer lockedSlots;
}
