package com.cqgc.samp.common;

import lombok.Getter;

/**
 * 统一错误码。业务码 5 位；HTTP 状态码与之对应。
 */
@Getter
public enum ErrorCode {

    SUCCESS(200, 200, "操作成功"),
    PARAM_INVALID(40001, 400, "参数校验失败"),
    UNAUTHORIZED(40101, 401, "未登录或令牌已过期"),
    LOGIN_FAILED(40102, 400, "账号或密码错误"),
    FORBIDDEN(40301, 403, "无访问权限"),
    NOT_FOUND(40401, 404, "资源不存在"),
    DUPLICATE_SUBMIT(40901, 409, "重复提交，请勿重试"),
    SAFETY_LOCKED(42301, 423, "安全锁开启，禁止下发指令"),
    RATE_LIMITED(42901, 429, "请求过于频繁，请稍后再试"),
    ACCOUNT_LOCKED(42301, 423, "账号连续登录失败已被锁定"),
    SERVER_ERROR(50001, 500, "服务异常，请稍后重试");

    private final int code;
    private final int httpStatus;
    private final String message;

    ErrorCode(int code, int httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
