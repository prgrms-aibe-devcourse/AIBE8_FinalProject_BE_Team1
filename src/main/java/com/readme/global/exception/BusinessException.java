package com.readme.global.exception;

import java.util.Map;
import lombok.Getter;

/**
 * 서비스 규칙에 맞지 않을 때 던진다. 응답은 GlobalExceptionHandler가 ErrorCode로 만든다.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    // 응답 errors에 함께 보낼 값 (예: 잠금이 풀리는 시각). 없으면 비어 있다
    private final Map<String, String> errors;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, Map.of());
    }

    public BusinessException(ErrorCode errorCode, Map<String, String> errors) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.errors = errors;
    }
}
