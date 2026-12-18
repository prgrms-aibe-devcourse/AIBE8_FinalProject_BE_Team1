# #48 탈퇴 계정 복구

- 이슈: #48 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

탈퇴 2주 안인 회원이 비밀번호까지 맞게 로그인하면 403 `MEMBER_WITHDRAWN_EXCEPTION`을 주고, `POST /api/public/auth/restore`로 복구하면 바로 로그인된다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/public/auth/restore` `{ email, password }` → 200 `{ accessToken }` + Refresh Token 쿠키 |
| 바뀐 것 | `AuthService` — 로그인·복구가 같이 쓰는 `authenticate()`(이메일·잠금·비밀번호), `issueTokens()` |
| 바뀐 것 | `Member` — `isRestorable()`, `restore()`, `WITHDRAWAL_GRACE_PERIOD`(14일)를 회원으로 옮김 |
| 에러 | `MEMBER_WITHDRAWN_EXCEPTION` (403), `RESTORABLE_MEMBER_NOT_FOUND_EXCEPTION` (404) |

## 흐름

```
POST /login {email, password}
 → authenticate(): 이메일 없음 401 / 잠김 423 / 비밀번호 틀림 401(횟수 +1)
 → 탈퇴했나?
      2주 안   → 403 MEMBER_WITHDRAWN_EXCEPTION   → 프론트: 「복구하시겠어요?」
      2주 지남 → 401 (없는 회원처럼)
 → 토큰 발급

POST /restore {email, password}       (같은 이메일·비밀번호를 그대로 보냄)
 → authenticate() (로그인과 같은 확인, 잠금도 같이 적용)
 → 2주 안 탈퇴 회원인가?  아니면 404 RESTORABLE_MEMBER_NOT_FOUND_EXCEPTION
 → deletedAt = NULL → 토큰 발급 (로그인과 같은 응답)
```

## 핵심 메서드

### `AuthService.authenticate()`

- 하는 일: 이메일 찾기 → 잠금 확인 → 비밀번호 확인을 로그인과 복구가 같이 쓴다.
- 왜: 복구 API로 비밀번호를 무한히 시도하지 못하게, 잠금 규칙도 똑같이 적용하려고.

### 탈퇴 사실은 비밀번호를 맞혔을 때만

- 왜: 비밀번호가 틀렸을 때 403을 주면, 남의 이메일을 넣어 보는 것만으로 "이 사람이 탈퇴했다"를 알 수 있다.

```java
Member member = authenticate(request, now);          // 비밀번호까지 맞아야 여기로 온다
if (member.isDeleted()) {
    throw new BusinessException(member.isRestorable(now)
            ? ErrorCode.MEMBER_WITHDRAWN_EXCEPTION : ErrorCode.LOGIN_FAILED_EXCEPTION);
}
```

## 다른 사람이 쓰는 법 (프론트)

- 로그인 응답이 403 `MEMBER_WITHDRAWN_EXCEPTION`이면 「복구하시겠어요?」 → 예 → 같은 이메일·비밀번호로 `POST /api/public/auth/restore` → 로그인 응답과 똑같이 처리

## 헷갈리기 쉬운 것

- **2주가 지났는데 아직 정리 전(새벽 4시 전)이면**: 이메일이 남아 있어도 로그인 401, 복구 404. 2주 판단은 스케줄러가 아니라 `deletedAt`으로 한다.

## 한계·다음 이슈

- 구글로만 가입한 회원의 복구는 구글 로그인 이슈에서 정한다 (비밀번호가 없음).
