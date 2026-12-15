package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 团长敏感操作审计日志实体，对应 audit_log 表
 * 注意：审计日志属于只增不改不删的历史留痕表，不继承 BaseEntity 的逻辑删除字段。
 */
@Data
@TableName("audit_log")
public class AuditLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long operatorId;

    private String actionType;

    private Long targetId;

    private String detailJson;

    private LocalDateTime createTime;
}
