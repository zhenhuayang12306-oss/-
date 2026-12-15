package com.eldercare.common.sensitive;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * 可感知老人归属与履约上下文的 VO 标记接口，供 SensitiveJsonSerializer 按行动态判断放行策略
 */
public interface ElderDataScoped {
    @JsonIgnore
    Long getScopedElderId();

    @JsonIgnore
    Long getScopedGridId();

    @JsonIgnore
    default Long getScopedVolunteerUserId() {
        return null;
    }

    @JsonIgnore
    default boolean isScopedInFulfillment() {
        return false;
    }
}
