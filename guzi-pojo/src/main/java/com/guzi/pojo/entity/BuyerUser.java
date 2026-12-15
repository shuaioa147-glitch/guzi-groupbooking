package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 买家/C端用户实体类，对应数据库 buyer_user 表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("buyer_user")
public class BuyerUser extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String password;

    private String nickname;

    private String avatar;

    /**
     * 信用分（默认 100，跑单扣分）
     */
    private Integer creditScore;

    /**
     * 状态：1正常，0拉黑
     */
    private Integer status;
}
