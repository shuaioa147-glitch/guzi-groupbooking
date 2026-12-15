package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 团长/管理员实体类，对应数据库 admin_leader 表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("admin_leader")
public class AdminLeader extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String password;

    private String nickname;

    private String phone;

    /**
     * 角色：SUPER_ADMIN / LEADER
     */
    private String role;

    /**
     * 状态：1启用，0禁用
     */
    private Integer status;
}
