# #44 로그인 실패 잠금

- 이슈: #44 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

비밀번호를 5번 틀리면 10분, 그 뒤로는 틀릴 때마다 30분 로그인을 잠그고 423 `LOGIN_LOCKED_EXCEPTION` + `errors.unlockAt`을 응답한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `Member` — `isLocked()`, `recordLoginFailure()`, `resetLoginFailure()` (칸 `loginFailCount`·`lockedUntil`은 이미 있었음) |
| 바뀐 것 | `AuthService.login()` — 잠금 확인 → 비밀번호 확인(틀리면 횟수 +1) → 성공하면 0으로 |
| 바뀐 것 (global) | `BusinessException`에 `errors` 추가, `GlobalExceptionHandler`가 응답 `errors`에 담음 |
| 에러 | `LOGIN_LOCKED_EXCEPTION` (423 Locked) |

## 흐름

```
POST /api/public/auth/login
 → AuthService.login()
      ① 이메일로 회원 찾기                   (없으면 401, 횟수 없음)
      ② 잠겨 있나? lockedUntil > 지금        (잠김 → 423, 비밀번호는 보지도 않음)
      ③ 비밀번호 맞나?
           틀림 → loginFailCount + 1
                  5번째면 10분, 6번째부터는 30분 잠금
                  → 방금 잠겼으면 423, 아니면 401
      ④ 탈퇴했나?                            (탈퇴 → 401)
      ⑤ 성공 → 횟수 0, 잠금 해제 → 토큰 발급
```

## 핵심 메서드

### `Member.recordLoginFailure()`

- 하는 일: 실패 횟수를 늘리고, 5번째면 10분, 그 뒤로는 실패마다 30분 잠근다.
- 왜 엔티티 안에: 잠금 규칙은 회원 자신의 상태라, 서비스가 필드를 직접 바꾸지 않고 회원에게 시킨다.

```java
loginFailCount++;
if (loginFailCount == LOCK_THRESHOLD) lockedUntil = now.plus(FIRST_LOCK_DURATION);       // 10분
else if (loginFailCount > LOCK_THRESHOLD) lockedUntil = now.plus(NEXT_LOCK_DURATION);    // 30분
```

### `@Transactional(noRollbackFor = BusinessException.class)`

- 하는 일: 비밀번호가 틀려 예외를 던져도, 늘린 실패 횟수는 DB에 저장한다.
- 왜: 기본 설정이면 예외가 나는 순간 트랜잭션이 되돌려져서 횟수가 영영 늘지 않는다.

### `BusinessException(errorCode, errors)` (global)

- 하는 일: 에러 응답의 `errors`에 추가 정보를 담는다.

```java
throw new BusinessException(ErrorCode.LOGIN_LOCKED_EXCEPTION, Map.of("unlockAt", "2026-12-04T16:01:01"));
// → 423 { "code": "LOGIN_LOCKED_EXCEPTION", "message": "...", "errors": { "unlockAt": "2026-12-04T16:01:01" } }
```

## 다른 사람이 쓰는 법

- 에러에 "언제까지", "다음 가능 시각" 같은 값을 같이 보내야 하면 `new BusinessException(ErrorCode.XXX, Map.of("키", "값"))`.

## 헷갈리기 쉬운 것

- **423 Locked**: "잠겼다"는 뜻의 상태 코드. 401(비번 틀림)·403(권한 없음)과 구분하려고 골랐다 (노션 「정해야 할 것」 7번).
- **잠금이 이메일이 있다는 걸 알려 준다**: 없는 이메일은 아무리 틀려도 401이고, 있는 이메일만 423이 된다. 5번 틀려야 알 수 있어서 받아들였다.
- **`unlockAt`은 서버 시간(한국 시간)**: 시간대 표시 없이 `2026-12-04T16:01:01` 모양이다.

## 한계·다음 이슈

- 탈퇴 회원 로그인은 아직 401. 탈퇴 계정 복구 이슈에서 403 `MEMBER_WITHDRAWN_EXCEPTION`으로 바꾼다.
