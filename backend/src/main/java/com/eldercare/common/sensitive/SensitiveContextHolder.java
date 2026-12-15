package com.eldercare.common.sensitive;

/**
 * 基于 ThreadLocal 的动态脱敏上下文持有器（由 SensitiveContextFilter 在 finally 中强制清理）
 */
public final class SensitiveContextHolder {
    private static final ThreadLocal<SensitiveContext> HOLDER = new ThreadLocal<>();

    private SensitiveContextHolder() {}

    public static void set(SensitiveContext context) {
        HOLDER.set(context);
    }

    public static SensitiveContext get() {
        return HOLDER.get();
    }

    public static void enableForceUnmask() {
        SensitiveContext ctx = HOLDER.get();
        if (ctx == null) {
            ctx = new SensitiveContext();
            HOLDER.set(ctx);
        }
        ctx.setForceUnmask(true);
    }

    public static void allowElderId(Long elderId) {
        if (elderId == null) {
            return;
        }
        SensitiveContext ctx = HOLDER.get();
        if (ctx == null) {
            ctx = new SensitiveContext();
            HOLDER.set(ctx);
        }
        ctx.getAllowedElderIds().add(elderId);
    }

    public static void clear() {
        HOLDER.remove();
    }
}
