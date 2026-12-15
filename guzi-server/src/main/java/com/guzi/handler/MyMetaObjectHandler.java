package com.guzi.handler;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.guzi.auth.StpBuyerUtil;
import com.guzi.auth.StpLeaderUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 公共字段自动填充处理器（现代企业级标准，替代苍穹外卖里手写反射的 AOP @AutoFill）
 * 底层逻辑：每次执行 MyBatis-Plus 的 insert() 或 updateById() 时，框架都会自动回调这里的方法，
 * 帮你把 createTime、updateTime、createUser、updateUser 填好，彻底消灭重复代码！
 */
@Slf4j
@Component
public class MyMetaObjectHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        Long currentUserId = resolveCurrentUserId();

        // strictInsertFill：只有当实体存在该字段且当前值为 null 时才填充，避免覆盖手动指定的值
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
        if (currentUserId != null) {
            this.strictInsertFill(metaObject, "createUser", Long.class, currentUserId);
            this.strictInsertFill(metaObject, "updateUser", Long.class, currentUserId);
        }
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        Long currentUserId = resolveCurrentUserId();
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
        if (currentUserId != null) {
            this.strictUpdateFill(metaObject, "updateUser", Long.class, currentUserId);
        }
    }

    /**
     * 智能识别当前请求线程是团长还是买家，从 Sa-Token 上下文(底层 ThreadLocal)中取出操作人 ID。
     * 如果是系统启动初始化或定时任务（无 HTTP 请求上下文），安全返回 0L 表示系统操作。
     */
    private Long resolveCurrentUserId() {
        try {
            if (StpLeaderUtil.isLogin()) {
                return StpLeaderUtil.getLoginId();
            }
            if (StpBuyerUtil.isLogin()) {
                return StpBuyerUtil.getLoginId();
            }
        } catch (Exception ignored) {
            // 非 Web 请求线程（例如启动初始化器、后台定时任务）会走到这里
        }
        return 0L;
    }
}
