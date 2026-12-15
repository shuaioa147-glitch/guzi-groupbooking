package com.guzi.aspect;

import com.guzi.auth.StpBuyerUtil;
import com.guzi.auth.StpLeaderUtil;
import com.guzi.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 防重复提交 AOP 切面（基于 Redis SETNX 原子加锁）
 * 底层逻辑：
 * 1. 按 "guzi:repeat:{userId}:{类名.方法名}" 拼出唯一锁 Key；
 * 2. 调用 Redis setIfAbsent(key, "1", lockSeconds, SECONDS) 原子抢锁：
 *    - 返回 true  -> 抢锁成功，放行执行业务逻辑；
 *    - 返回 false -> 说明几秒内已经点过一次，直接抛异常拦截！
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RepeatSubmitAspect {

    private final StringRedisTemplate stringRedisTemplate;

    @Around("@annotation(repeatSubmit)")
    public Object around(ProceedingJoinPoint joinPoint, RepeatSubmit repeatSubmit) throws Throwable {
        String userKey = resolveCurrentUserKey();
        String methodName = joinPoint.getSignature().toShortString();
        String lockKey = "guzi:repeat:" + userKey + ":" + methodName;

        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(lockKey, "1", repeatSubmit.lockSeconds(), TimeUnit.SECONDS);

        if (!Boolean.TRUE.equals(acquired)) {
            log.warn("触发防重复提交拦截: lockKey={}", lockKey);
            throw new BusinessException(repeatSubmit.message());
        }

        return joinPoint.proceed();
    }

    private String resolveCurrentUserKey() {
        if (StpBuyerUtil.isLogin()) {
            return "buyer:" + StpBuyerUtil.getLoginId();
        }
        if (StpLeaderUtil.isLogin()) {
            return "leader:" + StpLeaderUtil.getLoginId();
        }
        return "anonymous";
    }
}
