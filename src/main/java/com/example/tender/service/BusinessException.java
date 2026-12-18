package com.example.tender.service;

/** 可预期的业务规则异常，统一由 {@code GlobalExceptionHandler} 转成用户提示。 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }

    public static BusinessException of(String format, Object... args) {
        return new BusinessException(String.format(format, args));
    }
}
