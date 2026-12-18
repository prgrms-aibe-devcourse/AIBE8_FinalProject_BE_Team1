# #29 토큰 재발급과 로그아웃

- 이슈: #29 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

Access Token이 만료되면 Refresh Token 쿠키로 새 토큰을 받고(Refresh Token도 새로 바뀜), 로그아웃하면 Refresh Token을 지운다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/public/auth/reissue` — 쿠키로 재발급. 본문 `{ accessToken }` + 새 Refresh Token 쿠키 |
| API | `POST /api/public/auth/logout` — Refresh Token 삭제 + 쿠키 만료. 204 |
| 바뀐 것 | `AuthService` — `reissue()`, `logout()` |
| 바뀐 것 | `RefreshTokenStore` — `getMemberIdAndDelete()`(꺼내면서 지우기), `delete()` |
| 바뀐 것 | `RefreshTokenCookie` — `expire()` (Max-Age=0 쿠키) |
| 에러 | `INVALID_REFRESH_TOKEN_EXCEPTION` (401) |

## 흐름

### 재발급

```
POST /api/public/auth/reissue  (본문 없음, 쿠키 refreshToken)
 → AuthController.reissue()   @CookieValue로 쿠키 받기 (없으면 null)
 → AuthService.reissue()
      ① 쿠키가 없으면                                   → 401 INVALID_REFRESH_TOKEN_EXCEPTION
      ② Redis에서 꺼내면서 지우기 → 회원 ID              (없으면 401: 만료·이미 씀·로그아웃함)
      ③ 회원 찾기                                       (없거나 탈퇴했으면 401)
      ④ 새 Access Token + 새 Refresh Token(Redis 저장)
 → 응답: 본문 {accessToken} + Set-Cookie: 새 refreshToken
```

### 로그아웃

```
POST /api/public/auth/logout  (쿠키 refreshToken)
 → AuthService.logout()   쿠키가 있으면 Redis에서 지우기
 → 응답: 204 + Set-Cookie: refreshToken=; Max-Age=0
```

- 프론트는 API가 401을 받으면 재발급을 부르고, 받은 Access Token으로 원래 요청을 다시 보낸다. 재발급도 401이면 로그인 화면을 띄운다.

## 핵심 메서드

### `RefreshTokenStore.getMemberIdAndDelete()`

- 하는 일: Redis에서 회원 ID를 꺼내면서 그 키를 바로 지운다.
- 왜 한 번에: 꺼내기·지우기를 따로 하면, 같은 토큰으로 동시에 두 번 요청했을 때 둘 다 꺼낼 수 있다. Redis `GETDEL`은 한 명령이라 한 번만 성공한다.

```java
String memberId = redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + refreshToken);
return Optional.ofNullable(memberId).map(Long::valueOf);
```

### `AuthService.reissue()`

- 하는 일: 쓴 Refresh Token을 지우고, 새 Access Token과 새 Refresh Token을 준다.
- 왜 Refresh Token도 바꾸나(로테이션): 토큰을 훔쳐 가도 진짜 사용자가 먼저 재발급하면 훔친 토큰은 Redis에 없어서 못 쓴다.
- 왜 모든 실패가 같은 401인가: 프론트는 이유와 상관없이 "다시 로그인"만 하면 된다.

```java
Long memberId = refreshTokenStore.getMemberIdAndDelete(refreshToken)
        .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN_EXCEPTION));
Member member = memberRepository.findById(memberId)
        .filter(found -> !found.isDeleted())
        .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN_EXCEPTION));
```

- 탈퇴 확인에 `memberService.getMember()`를 쓰지 않은 이유: 그 메서드는 404를 던진다. 재발급에서는 401이어야 프론트가 로그인 화면으로 보낸다.

### `AuthService.logout()` + `RefreshTokenCookie.expire()`

- 하는 일: Redis에서 지우고, 같은 이름·경로의 쿠키를 Max-Age=0으로 보내 브라우저가 쿠키를 지우게 한다.
- 왜 쿠키가 없어도 204: 이미 로그아웃된 상태와 결과가 같다. 에러를 주면 프론트가 처리할 일만 늘어난다.
- 쿠키를 지우려면 만들 때와 **이름·경로(`Path=/api/public/auth`)가 같아야** 한다. 경로가 다르면 다른 쿠키로 보고 남는다.

## 헷갈리기 쉬운 것

- **`@CookieValue(required = false)`**: 쿠키가 없으면 `null`이 들어온다. `required = true`(기본값)면 스프링이 먼저 예외를 던져서 우리 401 응답이 나가지 않는다.
- **로그아웃해도 Access Token은 15분 동안 쓸 수 있다**: Access Token은 서버에 저장하지 않으므로 지울 수 없다. 프론트가 가지고 있던 Access Token을 버린다.
- **재발급·로그아웃이 `/api/public/**`에 있는 이유**: Access Token이 이미 만료된 상태에서 부르는 API다. 그리고 Refresh Token 쿠키는 `/api/public/auth` 아래로만 보내진다.

## 한계·다음 이슈

- 한 회원의 모든 기기 로그아웃(비밀번호 변경 USER-09)은 아직 안 된다. Redis가 `토큰 → 회원 ID` 방향만 저장해서, 회원 한 명의 토큰을 한꺼번에 찾을 수 없다.
- 다음: 로그인 실패 잠금 → 구글 로그인
