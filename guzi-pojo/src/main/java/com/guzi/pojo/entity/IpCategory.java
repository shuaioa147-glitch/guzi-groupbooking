package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * IP/作品分类实体类，对应 ip_category 表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ip_category")
public class IpCategory extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private Integer sort;

    /**
     * 状态：1启用，0停用
     */
    private Integer status;
}
