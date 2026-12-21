package com.eldercare.common.ratelimit;

import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.security.LoginUser;
import com.eldercare.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.concurrent.TimeUnit;

/**
 * Redis 接口限流与防双击重复提交 AOP 切面
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private static final String KEY_PREFIX = "eldercare:ratelimit:";

    private final StringRedisTemplate redisTemplate;

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint joinPoint, RateLimit rateLimit) throws Throwable {
        String subject = resolveSubject(rateLimit.limitType());
        String redisKey = KEY_PREFIX + rateLimit.key() + ":" + subject;

        Long currentCount = null;
        try {
            currentCount = redisTemplate.opsForValue().increment(redisKey);
            if (currentCount != null && currentCount == 1L) {
                redisTemplate.expire(redisKey, rateLimit.windowSeconds(), TimeUnit.SECONDS);
            }
        } catch (Exception ex) {
            // Redis 短时不可用时降级放行，避免阻塞核心业务
            log.warn("RateLimit Redis check failed for key={}, fail-open: {}", redisKey, ex.getMessage());
            return joinPoint.proceed();
        }

        if (currentCount != null && currentCount > rateLimit.maxRequests()) {
            log.warn("RateLimit triggered: key={}, count={}/{} in {}s",
                    redisKey, currentCount, rateLimit.maxRequests(), rateLimit.windowSeconds());
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, rateLimit.message());
        }
        return joinPoint.proceed();
    }

    private String resolveSubject(RateLimit.LimitType limitType) {
        if (limitType == RateLimit.LimitType.USER) {
            LoginUser user = SecurityUtils.currentUserOrNull();
            if (user != null && user.getUserId() != null) {
                return "u" + user.getUserId();
            }
        }
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            HttpServletRequest req = attrs.getRequest();
            String xff = req.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                return xff.split(",")[0].trim();
            }
            return req.getRemoteAddr();
        }
        return "local";
    }
}
