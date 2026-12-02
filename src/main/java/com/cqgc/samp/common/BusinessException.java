package com.cqgc.samp.common;

import lombok.Getter;

/**
 * 业务异常。携带业务码，由 GlobalExceptionHandler 统一转成 Result。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;
    private final int httpStatus;

    public BusinessException(String message) {
        this(ErrorCode.PARAM_INVALID.getCode(), ErrorCode.PARAM_INVALID.getHttpStatus(), message);
    }

    public BusinessException(int code, String message) {
        this(code, mapHttp(code), message);
    }

    public BusinessException(ErrorCode errorCode) {
        this(errorCode.getCode(), errorCode.getHttpStatus(), errorCode.getMessage());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        this(errorCode.getCode(), errorCode.getHttpStatus(), message);
    }

    private BusinessException(int code, int httpStatus, String message) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    private static int mapHttp(int code) {
        for (ErrorCode ec : ErrorCode.values()) {
            if (ec.getCode() == code) {
                return ec.getHttpStatus();
            }
        }
        return 200;
    }
}
