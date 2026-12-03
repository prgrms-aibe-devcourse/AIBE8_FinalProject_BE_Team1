package com.readme.global.exception;

import lombok.Getter;

/**
 * 서비스 규칙에 맞지 않을 때 던진다. 응답은 GlobalExceptionHandler가 ErrorCode로 만든다.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
