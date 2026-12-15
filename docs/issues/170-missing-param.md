# #170 필수 쿼리 파라미터가 빠지면 500 대신 400 응답

- 이슈: #170 · 담당: 태민 · 작성일: 2026-12-15

## 한 줄 요약

필수 `@RequestParam`이 빠진 요청이 500 대신 400 `INVALID_INPUT_EXCEPTION`을 받도록 공통 예외 처리를 추가했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `GlobalExceptionHandler.handleMissingServletRequestParameterException()` 추가 |
| 테스트 | `NewsControllerTest`에 category가 빠진 요청, block이 빠진 요청 |

- global 영역이라 팀장님께 수정 허락을 받고 진행했다.

## 흐름

```
GET /api/public/news?block=NEWS   (필수 category가 없음)
  → Spring이 컨트롤러를 부르기 전에 MissingServletRequestParameterException을 던짐
  → 전: 처리하는 핸들러가 없어 마지막 handleException()으로 감 → 500 INTERNAL_SERVER_ERROR_EXCEPTION
  → 후: handleMissingServletRequestParameterException() → 400 INVALID_INPUT_EXCEPTION
```

## 핵심 메서드

### `GlobalExceptionHandler.handleMissingServletRequestParameterException()`

- 하는 일: 필수 쿼리 파라미터가 빠진 요청을 400 `INVALID_INPUT_EXCEPTION`으로 응답한다.
- 왜 공통 처리기에: 필수 파라미터가 빠지는 문제는 뉴스 API만이 아니라 `@RequestParam`을 쓰는 모든 API에 해당한다. 우리 도메인 안에서만 막는 방법은 쓰지 않았다.
  - `required = false`로 받고 서비스나 컨트롤러에서 직접 예외 던지기: API마다 같은 검사를 반복해야 하고, 빠뜨린 API는 계속 500이 난다.
  - 컨트롤러에 `@ExceptionHandler` 두기: 그 컨트롤러에만 적용돼서 다른 컨트롤러는 그대로 500이다.
- 왜 `INVALID_INPUT_EXCEPTION`: 이슈에서 새 코드를 만들지 않고 기존 400 코드를 쓰기로 했다. `INVALID_TYPE_EXCEPTION`은 값이 있는데 타입이 틀린 경우(`MethodArgumentTypeMismatchException`)에 쓰는 코드다.
- 위치: 쿼리 값 관련 처리인 `MethodArgumentTypeMismatchException` 처리 바로 아래에 뒀다.

```java
@ExceptionHandler(MissingServletRequestParameterException.class)
public ResponseEntity<ErrorResponse> handleMissingServletRequestParameterException(
        MissingServletRequestParameterException e) {
    return toResponse(ErrorCode.INVALID_INPUT_EXCEPTION);
}
```

## 확인 결과

- 핸들러를 넣기 전에 새 테스트 2개를 돌려 `Status expected:<400> but was:<500>`으로 실패하는 것을 확인했다.
- 넣은 뒤 `./gradlew spotlessApply build`가 통과했다 (테스트 463개).
- `bootRun` 후 `GET /api/public/news?block=NEWS` → 400 `{"code":"INVALID_INPUT_EXCEPTION","message":"입력값이 올바르지 않습니다."}`. 서버 로그에 "처리하지 못한 예외"가 남지 않았다.

## 한계·다음 이슈

- 응답에 어느 파라미터가 빠졌는지는 담지 않는다. 다른 공통 처리와 같이 코드와 메시지만 준다.
- 필수 헤더나 쿠키가 빠질 때(`MissingRequestHeaderException`, `MissingRequestCookieException`)는 이 이슈 범위 밖이다.
