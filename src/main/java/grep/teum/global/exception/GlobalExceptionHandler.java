package grep.teum.global.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 모든 예외를 ErrorResponse 형식으로 바꿔서 응답한다. 새 에러는 ErrorCode에 한 줄 추가하면 되고, 이 파일은 팀장만 수정한다.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 서비스에서 던진 BusinessException
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException e) {
        ErrorCode errorCode = e.getErrorCode();
        return ResponseEntity.status(errorCode.getStatus()).body(ErrorResponse.of(errorCode, e.getErrors()));
    }

    // @Valid 검증 실패: 필드별 메시지를 errors에 담는다
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        ErrorCode errorCode = ErrorCode.INVALID_INPUT_EXCEPTION;
        return ResponseEntity.status(errorCode.getStatus()).body(ErrorResponse.of(errorCode, errors));
    }

    // 경로 변수·쿼리 파라미터에 붙인 검증(@Min 등) 실패
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleHandlerMethodValidationException(HandlerMethodValidationException e) {
        return toResponse(ErrorCode.INVALID_INPUT_EXCEPTION);
    }

    // 요청 본문이 없거나 JSON 형식이 잘못됨
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        return toResponse(ErrorCode.INVALID_JSON_EXCEPTION);
    }

    // 경로·쿼리 값의 타입이 다름 (예: /posts/abc)
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(
            MethodArgumentTypeMismatchException e) {
        return toResponse(ErrorCode.INVALID_TYPE_EXCEPTION);
    }

    // 필수 쿼리 파라미터가 빠짐 (예: /api/public/news?block=NEWS)
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingServletRequestParameterException(
            MissingServletRequestParameterException e) {
        return toResponse(ErrorCode.INVALID_INPUT_EXCEPTION);
    }

    // 올린 파일이 spring.servlet.multipart.max-file-size보다 클 때
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e) {
        return toResponse(ErrorCode.FILE_TOO_LARGE_EXCEPTION);
    }

    // 파일을 받는 API에 파일이 없거나 multipart 요청이 아닐 때
    @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
    public ResponseEntity<ErrorResponse> handleMissingFile(Exception e) {
        return toResponse(ErrorCode.INVALID_INPUT_EXCEPTION);
    }

    // 없는 경로
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFoundException(NoResourceFoundException e) {
        return toResponse(ErrorCode.PATH_NOT_FOUND_EXCEPTION);
    }

    // 경로는 있지만 HTTP 메서드가 다름
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpRequestMethodNotSupportedException(
            HttpRequestMethodNotSupportedException e) {
        return toResponse(ErrorCode.METHOD_NOT_ALLOWED_EXCEPTION);
    }

    // DB 제약 조건 위반 (UNIQUE 중복 등). 서비스에서 먼저 검사해 BusinessException을 던지는 것이 기본이다
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException(DataIntegrityViolationException e) {
        log.warn("DB 제약 조건 위반", e);
        return toResponse(ErrorCode.DATA_CONFLICT_EXCEPTION);
    }

    // 위에서 처리하지 못한 예외. 원인은 로그로 남기고 사용자에게는 내부 정보를 보여 주지 않는다
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception e) {
        log.error("처리하지 못한 예외", e);
        return toResponse(ErrorCode.INTERNAL_SERVER_ERROR_EXCEPTION);
    }

    private ResponseEntity<ErrorResponse> toResponse(ErrorCode errorCode) {
        return ResponseEntity.status(errorCode.getStatus()).body(ErrorResponse.from(errorCode));
    }
}
