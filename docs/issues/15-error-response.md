# #15 실패 응답 모양 통일 (ErrorCode, GlobalExceptionHandler)

- 이슈: #15 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

어디서 실패하든 응답은 HTTP 상태코드 + `{ code, message, errors }` 한 가지 모양이고, 팀원은 `throw new BusinessException(ErrorCode.XXX_EXCEPTION)` 한 줄로 에러를 낸다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `ErrorCode` — 에러별 HTTP 상태와 메시지. 공통 9개 + 담당자별 구역(영서·현정·태민·지웅) |
| 새 클래스 | `BusinessException` — `ErrorCode`를 담아 던지는 예외 |
| 새 클래스 | `ErrorResponse` — 실패 응답 본문 `{ code, message, errors }` |
| 새 클래스 | `GlobalExceptionHandler` — 예외 종류별로 `ErrorCode`를 골라 `ErrorResponse`로 응답 |
| 바뀐 것 | `SecurityConfig` — 필터에서 막힌 401·403도 같은 JSON으로 응답 |
| 문서 | 문서·package-info에서 `ApiResponse` 언급 정리 (만들지 않기로 함) |

- 위 파일은 모두 `global/exception` 패키지. 성공 응답은 감싸지 않고 DTO를 그대로 반환한다.

## 흐름

```
① 컨트롤러·서비스에서 예외 발생
 → GlobalExceptionHandler가 예외 종류로 골라 받음
      BusinessException                   → 그 예외에 담긴 ErrorCode
      @Valid 실패                          → 400 INVALID_INPUT_EXCEPTION + errors{필드: 메시지}
      경로·쿼리 값 검증(@Min 등) 실패          → 400 INVALID_INPUT_EXCEPTION
      JSON 형식 오류 / 값 타입 다름          → 400 INVALID_JSON_EXCEPTION / INVALID_TYPE_EXCEPTION
      없는 경로 / 메서드 다름                → 404 PATH_NOT_FOUND_EXCEPTION / 405 METHOD_NOT_ALLOWED_EXCEPTION
      DB 제약 위반(UNIQUE 중복 등)          → 409 DATA_CONFLICT_EXCEPTION (로그 warn)
      그 밖의 모든 예외                     → 500 INTERNAL_SERVER_ERROR_EXCEPTION (로그 error)
 → ResponseEntity.status(상태).body(ErrorResponse)

② Security 필터에서 막힘 (컨트롤러까지 못 감)
 → SecurityConfig.writeErrorResponse()  → 401 UNAUTHORIZED_EXCEPTION / 403 FORBIDDEN_EXCEPTION
```

```json
{ "code": "INVALID_INPUT_EXCEPTION", "message": "입력값이 올바르지 않습니다.", "errors": { "email": "이메일은 필수입니다." } }
```

- `@RestControllerAdvice`: 모든 컨트롤러에서 던져진 예외를 한곳에서 받아 응답으로 바꾸는 클래스에 붙인다.

## 핵심 메서드

### `ErrorCode` (enum)

- 하는 일: 에러 하나 = 상수 하나. 상수 이름이 응답의 `code`, 값이 상태와 `message`가 된다.
- 왜 담당자별 구역: 각자 자기 구역에만 추가하면 같은 줄을 고치지 않아 Git 충돌이 나지 않는다.

```java
// 회원·친구·신고·커뮤니티·게임 (영서)
DUPLICATE_EMAIL_EXCEPTION(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
MEMBER_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
```

### `GlobalExceptionHandler.handleMethodArgumentNotValidException()`

- 하는 일: `@Valid`에 걸린 필드마다 첫 번째 메시지를 `errors`에 담는다.
- 왜 `putIfAbsent`: 한 필드에 검증이 여러 개 걸려도 메시지는 하나만 보여 주려고.

```java
for (FieldError error : e.getBindingResult().getFieldErrors()) {
    errors.putIfAbsent(error.getField(), error.getDefaultMessage());
}
```

### `GlobalExceptionHandler.handleException()`

- 하는 일: 위에서 못 받은 예외를 모두 500으로 바꾼다.
- 왜: 원인은 로그로 남기고, 사용자에게는 내부 정보(예외 메시지·클래스 이름)를 보여 주지 않는다.

### `SecurityConfig.writeErrorResponse()`

- 하는 일: 401·403을 `ErrorResponse` JSON(UTF-8)으로 직접 써서 응답한다.
- 왜: Security 필터에서 막힌 요청은 컨트롤러까지 가지 않아 `GlobalExceptionHandler`를 거치지 않는다.

## 다른 사람이 쓰는 법

1. 같은 뜻의 상수가 이미 있는지 `ErrorCode`에서 검색한다 (예: 회원 조회 실패는 `MEMBER_NOT_FOUND_EXCEPTION` 하나를 모두 재사용).
2. 없으면 **자기 구역**에 한 줄 추가: `XXX_EXCEPTION(HttpStatus.상태, "사용자에게 보일 메시지"),` (이름은 `_EXCEPTION`으로 끝낸다)
3. 서비스에서 던진다: `throw new BusinessException(ErrorCode.XXX_EXCEPTION);`

- 새 예외 클래스를 만들지 않는다. `GlobalExceptionHandler`는 팀장만 수정한다.
- 성공 응답은 DTO를 그대로 반환한다 (`ApiResponse`로 감싸지 않음). 왜: 성공·실패는 HTTP 상태코드로 이미 구분된다. 감싸면 프론트가 매번 `.data`를 한 번 더 꺼내야 한다.
- UNIQUE 중복은 DB 오류(409 공통 메시지)에 기대지 말고 서비스에서 먼저 검사해 전용 `ErrorCode`를 던진다.
- 프론트는 실패 시 `error.response.data.code`로 분기한다 (예: `UNAUTHORIZED_EXCEPTION` → 로그인 모달).

## 헷갈리기 쉬운 것

- **`@JsonInclude(NON_EMPTY)`**: `errors`가 비어 있으면 JSON에서 키 자체가 빠진다. 그래서 `@Valid` 실패 때만 `errors`가 보인다.
- **`ErrorResponse.from()` vs `of()`**: `from`은 `ErrorCode`만, `of`는 `errors`까지 담는다.
- **`BusinessException`이 `RuntimeException`인 이유**: 언체크 예외라 메서드마다 `throws`를 적지 않아도 된다.
- **핸들러 고르는 순서**: 예외 클래스와 가장 가까운 핸들러가 먼저다. `Exception` 핸들러는 다른 데 안 걸릴 때만 쓰인다.
