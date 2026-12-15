package com.guzi.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guzi.auth.StpLeaderUtil;
import com.guzi.mapper.AuditLogMapper;
import com.guzi.pojo.entity.AuditLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 团长高敏操作审计日志 AOP 切面
 * 底层逻辑：
 * 1. @AfterReturning 只在目标业务方法“成功执行且没有抛异常”后才触发，避免把被拦截的失败操作误记成已修改；
 * 2. 通过反射/JoinPoint 自动提取操作团长 ID、目标 ID（默认取第一个 Long 参数或返回值为 Long）及参数 JSON 快照；
 * 3. 零侵入业务代码，Service 方法里一行写日志的逻辑都不用写！
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AdminAuditLogAspect {

    private final AuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    @AfterReturning(value = "@annotation(adminAuditLog)", returning = "result")
    public void recordAuditLog(JoinPoint joinPoint, AdminAuditLog adminAuditLog, Object result) {
        try {
            Long operatorId = StpLeaderUtil.isLogin() ? StpLeaderUtil.getLoginId() : 0L;
            Object[] args = joinPoint.getArgs();

            // 智能提取目标业务 ID：优先取第一个 Long 型入参，若无则看方法返回值是否为 Long
            Long targetId = 0L;
            for (Object arg : args) {
                if (arg instanceof Long id) {
                    targetId = id;
                    break;
                }
            }
            if (targetId == 0L && result instanceof Long id) {
                targetId = id;
            }

            AuditLog entity = new AuditLog();
            entity.setOperatorId(operatorId);
            entity.setActionType(adminAuditLog.actionType());
            entity.setTargetId(targetId);
            entity.setDetailJson(objectMapper.writeValueAsString(args));
            entity.setCreateTime(LocalDateTime.now());
            auditLogMapper.insert(entity);
        } catch (Exception ex) {
            // 审计日志写入异常仅记录告警，不反向破坏主业务提交
            log.warn("写入团长操作审计日志失败: actionType={}", adminAuditLog.actionType(), ex);
        }
    }
}
