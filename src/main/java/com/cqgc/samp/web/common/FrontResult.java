package com.cqgc.samp.web.common;

import lombok.Data;

import java.io.Serializable;

/**
 * BFF 统一响应体。code=0 表示成功（前端 request.js 的唯一判据），
 * 与 legacy 的 {@link com.cqgc.samp.common.Result}（code=200）刻意区分，两者不可混用。
 */
@Data
public class FrontResult<T> implements Serializable {

    /** 成功码：前端 request.js 只认 0 */
    public static final int SUCCESS_CODE = 0;
    public static final String SUCCESS_MESSAGE = "操作成功";

    private Integer code;
    private String message;
    private T data;

    public FrontResult() {
    }

    public FrontResult(Integer code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> FrontResult<T> ok(T data) {
        return new FrontResult<>(SUCCESS_CODE, SUCCESS_MESSAGE, data);
    }

    public static <T> FrontResult<T> ok(String message, T data) {
        return new FrontResult<>(SUCCESS_CODE, message, data);
    }

    public static <T> FrontResult<T> fail(int code, String message) {
        return new FrontResult<>(code, message, null);
    }
}
