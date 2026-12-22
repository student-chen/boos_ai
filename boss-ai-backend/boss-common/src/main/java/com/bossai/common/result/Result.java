package com.bossai.common.result;

import lombok.Data;

@Data
public class Result<T> {
    private int code;
    private String message;
    private T data;
    private String traceId;

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = 200;
        r.message = "已成功处理数据";
        r.data = data;
        r.traceId = com.bossai.common.web.TraceContext.currentTraceId();
        return r;
    }

    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        r.traceId = com.bossai.common.web.TraceContext.currentTraceId();
        return r;
    }

    public static <T> Result<T> fail(com.bossai.common.exception.ErrorCode errorCode) {
        return fail(errorCode.getCode(), errorCode.getMessage());
    }

    public Result<T> traceId(String traceId) {
        this.traceId = traceId;
        return this;
    }
}
