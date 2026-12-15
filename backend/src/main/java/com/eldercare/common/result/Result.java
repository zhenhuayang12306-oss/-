package com.eldercare.common.result;

import lombok.Data;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 全局统一 API 响应结构
 */
@Data
public class Result<T> {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int code;
    private String message;
    private T data;
    private String timestamp;
    private String traceId;

    public static <T> Result<T> success(T data) {
        return success("操作成功", data);
    }

    public static <T> Result<T> success(String message, T data) {
        Result<T> r = new Result<>();
        r.setCode(ErrorCode.SUCCESS.getCode());
        r.setMessage(message);
        r.setData(data);
        r.setTimestamp(LocalDateTime.now().format(FMT));
        r.setTraceId(UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        return r;
    }

    public static Result<Void> ok() {
        return success("操作成功", null);
    }

    public static <T> Result<T> fail(ErrorCode errorCode) {
        return fail(errorCode.getCode(), errorCode.getMessage());
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String detail) {
        return fail(errorCode.getCode(), detail);
    }

    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.setCode(code);
        r.setMessage(message);
        r.setTimestamp(LocalDateTime.now().format(FMT));
        r.setTraceId(UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        return r;
    }
}
