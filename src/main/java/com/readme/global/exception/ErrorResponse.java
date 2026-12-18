package com.readme.global.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

/**
 * 실패 응답 형식. errors는 입력값 검증에 실패했을 때만 담기고, 비어 있으면 JSON에서 빠진다.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(String code, String message, Map<String, String> errors) {

    public static ErrorResponse from(ErrorCode errorCode) {
        return new ErrorResponse(errorCode.name(), errorCode.getMessage(), Map.of());
    }

    public static ErrorResponse of(ErrorCode errorCode, Map<String, String> errors) {
        return new ErrorResponse(errorCode.name(), errorCode.getMessage(), errors);
    }
}
