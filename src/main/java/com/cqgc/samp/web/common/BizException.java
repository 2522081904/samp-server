package com.cqgc.samp.web.common;

import lombok.Getter;

/**
 * BFF 业务异常。由 FrontExceptionAdvice 转成 HTTP 200 + {code,message}，
 * 前端按 body.code 弹提示。错误码沿用后端既有枚举，不新造。
 */
@Getter
public class BizException extends RuntimeException {

    public static final int CODE_PARAM = 40001;
    public static final int CODE_UNAUTHORIZED = 40101;
    public static final int CODE_LOGIN_FAILED = 40102;
    public static final int CODE_FORBIDDEN = 40301;
    public static final int CODE_NOT_FOUND = 40401;
    public static final int CODE_SERVER = 50001;

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public static BizException notFound(String what) {
        return new BizException(CODE_NOT_FOUND, (what == null || what.isEmpty() ? "资源" : what) + "不存在");
    }

    public static BizException param(String message) {
        return new BizException(CODE_PARAM, message);
    }
}
