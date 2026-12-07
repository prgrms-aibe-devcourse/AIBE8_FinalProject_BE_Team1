# #46 회원 탈퇴

- 이슈: #46 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

`DELETE /api/members/me`로 탈퇴하면 모든 기기에서 로그아웃되고, 2주 동안은 같은 이메일로 다시 가입할 수 없으며, 2주가 지나면 개인정보를 비운다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `DELETE /api/members/me` — 본문 `{ "password" }`(이메일 가입 회원만) → 204 + 쿠키 만료 |
| 바뀐 것 (global) | `RefreshTokenStore` — 회원별 토큰 목록(`member_refresh_tokens:{회원 ID}`)과 `deleteAll()` |
| 새 클래스 | `MemberCleanupScheduler` — 매일 새벽 4시 탈퇴 2주 지난 회원 정리 |
| 새 클래스 (global) | `SchedulingConfig` — `@Scheduled`를 켬 |
| 바뀐 것 | `Member` — `withdraw()`, `clearPersonalInfo()` / `MemberService` — `withdraw()`, `clearWithdrawnMembers()`, 가입 시 탈퇴 이메일 확인 |
| 에러 | `PASSWORD_MISMATCH_EXCEPTION` (401), `WITHDRAWN_EMAIL_EXCEPTION` (409), 5번 틀리면 `LOGIN_LOCKED_EXCEPTION` (423) |
| 바뀐 것 | `AuthService.validatePassword()` — 비밀번호를 다시 물을 때 로그인과 같은 실패 횟수로 잠근다 |

## 흐름

```
DELETE /api/members/me  {password}   (Access Token 필요)
 → MemberService.withdraw()
      ① 회원 찾기 (getMember)
      ② 비밀번호 확인 (구글로만 가입한 회원은 건너뜀)   (틀리면 401 PASSWORD_MISMATCH_EXCEPTION,
         AuthService.validatePassword                    5번째부터 423 LOGIN_LOCKED_EXCEPTION. 로그인과 같은 횟수)
      ③ deletedAt = 지금                                  ← 2주 안에는 이 값을 지우면 복구
      ④ RefreshTokenStore.deleteAll() → 모든 기기 로그아웃
 → 204 + Set-Cookie: refreshToken=; Max-Age=0

2주 안에 같은 이메일로 가입 → 409 WITHDRAWN_EMAIL_EXCEPTION (중복 확인은 false)

매일 04:00 MemberCleanupScheduler
 → 탈퇴한 지 14일 지났고 이메일이 남은 회원 → 이메일·닉네임·비밀번호·구글 ID를 NULL
 → 같은 이메일·닉네임을 다시 쓸 수 있게 됨
```

## 핵심 메서드

### `RefreshTokenStore.deleteAll()` + 회원별 토큰 목록

- 하는 일: 회원 한 명의 Refresh Token을 한 번에 지운다 (모든 기기 로그아웃).
- 왜 목록이 필요한가: 지금까지 Redis에는 `토큰 → 회원 ID`만 있어서, 회원 ID로 그 회원의 토큰을 찾을 방법이 없었다. 토큰을 만들 때 `member_refresh_tokens:{회원 ID}`(Set, 중복 없는 목록)에도 같이 넣는다.

```java
redisTemplate.opsForSet().add(MEMBER_TOKENS_KEY_PREFIX + memberId, refreshToken);   // 만들 때
Set<String> refreshTokens = redisTemplate.opsForSet().members(memberTokensKey);       // 전부 지울 때
redisTemplate.delete(refreshTokens.stream().map(token -> KEY_PREFIX + token).toList());
```

### `MemberService.clearWithdrawnMembers()`

- 하는 일: 탈퇴한 지 2주가 지난 회원의 개인정보를 비운다. 줄 자체는 지우지 않는다.
- 왜 줄을 남기나: 나중에 게시글·채팅 등이 이 회원 ID를 가리킨다. 줄을 지우면 그 글들이 깨진다. 글은 "탈퇴한 사용자"로 보이다가 커뮤니티 쪽에서 지운다.

## 헷갈리기 쉬운 것

- **탈퇴 직후 Access Token**: 서버에 저장하지 않아서 최대 15분 남는다. 하지만 회원 조회(`getMember`)가 탈퇴 회원을 걸러서 `/api/members/me`는 404가 된다.
- **`@RequestBody(required = false)`**: 구글로만 가입한 회원은 비밀번호가 없어 본문 없이 보낸다.
- **비밀번호 틀린 횟수는 로그인과 함께 센다**: 탈퇴에서 5번 틀리면 로그인도 잠긴다. Access Token을 훔친 사람이 탈퇴 API로 비밀번호를 계속 맞혀 보는 걸 막는다. `withdraw()`와 `validatePassword()` 둘 다 `noRollbackFor = BusinessException.class`여야 실패 횟수가 저장된다 (안쪽 메서드가 예외로 트랜잭션을 "되돌리기"로 표시하면 바깥에서 커밋할 수 없다).
- **스케줄러 시간은 서버 시간** (cron `0 0 4 * * *` = 매일 04:00:00).

## 한계·다음 이슈

- 정지 기간 탈퇴 금지 → 제재를 만들 때. 게시글·댓글·반응 삭제 → 커뮤니티를 만들 때.
- 탈퇴 계정 복구 → 다음 이슈.
