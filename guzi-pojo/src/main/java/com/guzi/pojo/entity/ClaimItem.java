package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 认领明细表实体（全系统最核心的枢纽表），对应 claim_item 表
 * 同时承载：商品快照 + 排表顺位 + 双轨状态机 + 定金超时倒计时 + 合箱包裹外键
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("claim_item")
public class ClaimItem extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String claimNo;

    private Long poolId;

    private Long skuId;

    private Long userId;

    /**
     * 商品快照字段（防止团长事后改名改价影响历史账单与打包单）
     */
    private String poolTitle;
    private String roleName;
    private String roleImage;
    private BigDecimal unitPrice;

    /**
     * 两段式金额拆分：应付定金 + 应付尾款 = unitPrice
     */
    private BigDecimal depositAmount;
    private BigDecimal balanceAmount;

    /**
     * Redis ZSET 排表顺位（第 1 位、第 2 位...）
     */
    private Integer queueRank;

    /**
     * 定金支付截止时间（默认下单后 15 分钟，用于延迟队列/定时任务跑单递补）
     */
    private LocalDateTime depositExpireTime;

    /**
     * 【轨道一】资金状态：0待付定金 1已付定金 2货款已结清 3超时释放 4已退款
     */
    private Integer fundStatus;

    /**
     * 【轨道二】物理状态：0预售未发 1国际转运中 2已到团长仓 3已合箱待发 4已发货 5已签收
     */
    private Integer physicalStatus;

    /**
     * 合箱包裹单 ID（板块六合箱时回填，未合箱为 NULL）
     */
    private Long parcelId;
}
