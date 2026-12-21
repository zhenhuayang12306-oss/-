package com.eldercare.common.ratelimit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 基于 Redis 滑动/固定时间窗的接口限流与防重复提交注解
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /**
     * 业务限流键前缀
     */
    String key();

    /**
     * 统计时间窗口（秒）
     */
    int windowSeconds() default 60;

    /**
     * 时间窗口内允许的最大请求次数
     */
    int maxRequests() default 20;

    /**
     * 限流维度：按客户端 IP 或当前登录用户 ID
     */
    LimitType limitType() default LimitType.IP;

    /**
     * 触发限流时的提示信息
     */
    String message() default "请求过于频繁，请稍后再试";

    enum LimitType {
        IP,
        USER
    }
}
