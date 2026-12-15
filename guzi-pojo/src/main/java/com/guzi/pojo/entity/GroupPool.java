package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 拼团商品池主表实体（整盒强耦合容器），对应 group_pool 表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("group_pool")
public class GroupPool extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long categoryId;

    private Long leaderId;

    private String title;

    private String coverImage;

    /**
     * 开团盒数
     */
    private Integer boxCount;

    /**
     * 进货总成本价（发布开团防亏本硬校验基准）
     */
    private BigDecimal boxCost;

    /**
     * 定金比例（如 0.50 表示先付 50% 定金，1.00 表示全款）
     */
    private BigDecimal depositRate;

    /**
     * 热捆冷配比（0 不捆绑；1 表示认领 1 个热角须捆绑 1 个冷角）
     */
    private Integer bindRatio;

    /**
     * 成团阈值比例（如 0.85 表示总金额覆盖 85% 即可成团）
     */
    private BigDecimal minSuccessRate;

    private LocalDateTime openTime;

    private LocalDateTime closeTime;

    /**
     * 预计到货月份（如 2026-09）
     */
    private String estimatedArrival;

    /**
     * 池状态：0草稿 1预热中 2排表中 3已成团 4已流团 5已完结
     */
    private Integer poolStatus;
}
