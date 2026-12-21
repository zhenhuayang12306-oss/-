package com.eldercare.common.result;

import lombok.Getter;

/**
 * 全局业务错误码枚举（与 docs/specs/api-design.md 100% 对齐）
 */
@Getter
public enum ErrorCode {
    SUCCESS(200, "操作成功"),
    PARAM_INVALID(40001, "请求参数校验失败"),
    UNAUTHORIZED(40101, "未登录或令牌缺失"),
    TOKEN_EXPIRED(40102, "登录已失效，请重新登录"),
    BAD_CREDENTIALS(40103, "用户名/手机号或密码错误，或账号已禁用"),
    ACCESS_DENIED(40301, "权限不足，禁止访问"),
    GRID_SCOPE_DENIED(40302, "越权操作非所属网格数据"),
    RESOURCE_NOT_FOUND(40401, "请求的资源不存在"),
    ORDER_ALREADY_GRABBED(40901, "该工单已被其他志愿者认领"),
    OPTIMISTIC_LOCK_CONFLICT(40902, "系统繁忙，请刷新后重试"),
    ITEM_STOCK_INSUFFICIENT(40903, "爱心驿站物资库存不足"),
    BALANCE_INSUFFICIENT(42201, "公益补贴与可用时间币合计不足，请通过亲情转赠补充或联系网格员"),
    ACTIVE_ORDER_LIMIT(42202, "当前在途工单数已达上限，请先完成现有服务"),
    FAMILY_BIND_INVALID(42203, "未建立有效亲情绑定关系，禁止执行此操作"),
    ORDER_STATUS_INVALID(42204, "当前工单状态不允许执行此操作"),
    WEIGHT_SUM_INVALID(42205, "推荐派单四项权重之和必须等于 1.0 且均不为负"),
    VERIFY_CODE_INVALID(42206, "8 位核销码无效或已核销/已取消"),
    TOO_MANY_REQUESTS(42901, "请求过于频繁，请稍后再试"),
    INTERNAL_ERROR(50000, "服务器内部异常，请稍后重试");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
