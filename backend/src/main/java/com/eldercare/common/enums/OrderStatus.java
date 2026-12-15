package com.eldercare.common.enums;

/**
 * 助老服务工单 8 状态枚举（与 07-state-order.puml 严格一致）
 */
public enum OrderStatus {
    PENDING,
    ACCEPTED,
    IN_SERVICE,
    WAIT_EVALUATE,
    REVIEW_REQUIRED,
    COMPLETED,
    CANCELLED,
    REJECTED
}
