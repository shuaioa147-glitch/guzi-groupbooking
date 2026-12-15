package com.guzi.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 所有数据库实体类的公共父类
 * 好处：把 10 张表都有的 5 个公共审计字段抽到这里，子类只要 extends BaseEntity 就能自动继承，
 * 再配合 MyMetaObjectHandler，新增/修改数据时这几个字段全自动赋值，一行手写 set 都不用写！
 */
@Data
public abstract class BaseEntity implements Serializable {

    /**
     * 创建时间（仅在 INSERT 插入时自动填充）
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间（在 INSERT 和 UPDATE 时都自动填充）
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 创建人 ID（仅在 INSERT 时自动填充当前登录用户 ID）
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    /**
     * 更新人 ID（在 INSERT 和 UPDATE 时自动填充当前登录用户 ID）
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除标记：0正常，1已删除
     * 加了 @TableLogic 后，调用 deleteById 时 MyBatis-Plus 不会真删数据，而是自动执行 UPDATE ... SET is_deleted = 1
     */
    @TableLogic
    private Integer isDeleted;
}
