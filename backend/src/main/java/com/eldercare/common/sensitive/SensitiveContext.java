package com.eldercare.common.sensitive;

import lombok.Data;

import java.util.HashSet;
import java.util.Set;

/**
 * 当前请求的敏感数据脱敏上下文
 */
@Data
public class SensitiveContext {
    private Long userId;
    private Set<String> roles = new HashSet<>();
    private Long userGridId;
    /** 仅管理员调用强制审计明文接口时显式置为 true */
    private boolean forceUnmask = false;
    /** 本人或已绑定亲属老人 ID 集合 */
    private Set<Long> allowedElderIds = new HashSet<>();

    public boolean hasRole(String roleCode) {
        return roles != null && roles.contains(roleCode);
    }
}
