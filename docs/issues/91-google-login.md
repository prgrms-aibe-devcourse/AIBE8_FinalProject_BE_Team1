# #91 구글 로그인

- 이슈: #91 · 담당: 영서 · 작성일: 2026-12-10

## 한 줄 요약

구글 계정으로 로그인하면 처음엔 자동 가입되고, Refresh Token 쿠키를 받은 채 프론트 콜백 주소(`/oauth2/callback`)로 돌아간다. 실패하면 같은 주소에 `?error=에러코드`를 붙여 보낸다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 경로 | `GET /oauth2/authorization/google` — 로그인 시작(구글로 보냄), `GET /login/oauth2/code/google` — 구글이 돌려보내는 주소. 둘 다 스프링 `oauth2Login`이 처리 |
| 새 클래스 | `OAuth2SuccessHandler` — 구글 로그인 성공 뒤 회원 처리, 쿠키, 프론트로 redirect |
| 새 클래스 | `OAuth2FailureHandler` — 구글 쪽 실패(동의 화면 [취소] 등)를 프론트로 redirect |
| 새 클래스 | `NicknameGenerator` — 구글 회원 닉네임 `user` + 숫자 6자리 |
| 새 클래스 | `FriendCodeGenerator` — 친구 코드 발급을 `MemberService`에서 꺼내 이메일·구글 가입이 같이 씀 |
| 새 클래스 | `PasswordEncoderConfig` — `PasswordEncoder`를 `SecurityConfig`에서 분리 (순환 참조 해결) |
| 바뀐 것 | `AuthService.googleLogin()`, `Member.createByGoogle()`, `MemberRepository.findByGoogleId()` |
| 설정 | `spring.security.oauth2.client.registration.google`(`.env`의 `GOOGLE_CLIENT_ID`·`GOOGLE_CLIENT_SECRET`), `readme.oauth2.redirect-uri` |
| 에러 | `GOOGLE_EMAIL_ALREADY_REGISTERED_EXCEPTION` (409), `GOOGLE_LOGIN_FAILED_EXCEPTION` (401) — 둘 다 응답이 아니라 redirect 주소의 `?error=`로 전달 |

## 흐름

```
GET /oauth2/authorization/google → (스프링) 구글 로그인 페이지로 302
 → 사용자: 계정 선택·동의
 → 구글: GET /login/oauth2/code/google?code=... → (스프링) code로 구글 사용자 정보 받기
      실패([취소] 등) → OAuth2FailureHandler → 302 /oauth2/callback?error=GOOGLE_LOGIN_FAILED_EXCEPTION
 → OAuth2SuccessHandler: sub(googleId), email 꺼내기
 → AuthService.googleLogin()
      ① findByGoogleId → 없으면 가입
           이메일로 가입된 주소면 → 302 ?error=GOOGLE_EMAIL_ALREADY_REGISTERED_EXCEPTION
      ② 탈퇴했나?  2주 안 → 복구 / 2주 지남 → 302 ?error=GOOGLE_LOGIN_FAILED_EXCEPTION
      ③ 토큰 발급
 → Refresh Token 쿠키 붙이기 → 302 /oauth2/callback
 → 프론트: POST /api/public/auth/reissue 로 Access Token 받기 (이메일 로그인과 같은 길)
```

## 핵심 메서드

### `AuthService.googleLogin()`

- 하는 일: 구글 ID로 회원을 찾고, 없으면 가입, 탈퇴 2주 안이면 복구한 뒤 토큰을 준다.
- 왜 같은 이메일을 막나: 이메일 가입에는 이메일 인증이 없다. 자동으로 연결하면 남의 주소로 먼저 가입해 둔 사람이 계정을 같이 쓸 수 있다.
- 왜 자동 복구인가: 구글 회원은 비밀번호가 없어 이메일 회원처럼 「비밀번호 다시 넣고 복구」를 할 수 없다. 구글 로그인을 다시 한 것 자체를 본인 확인·복구 의사로 본다.

```java
if (member.isDeleted()) {
    if (!member.isRestorable(LocalDateTime.now())) {
        throw new BusinessException(ErrorCode.GOOGLE_LOGIN_FAILED_EXCEPTION);
    }
    member.restore();
}
```

### `OAuth2SuccessHandler.onAuthenticationSuccess()`

- 하는 일: 쿠키를 붙이고 프론트 콜백으로 redirect. 막히면(`BusinessException`) 에러 코드를 붙여 redirect.
- 왜 쿠키가 먼저인가: `sendRedirect`를 부르는 순간 응답이 나가서, 그 뒤에 붙인 헤더는 브라우저에 가지 않는다.
- 왜 Access Token을 주소에 안 붙이나: 주소는 브라우저 기록에 남는다. 쿠키만 심고 프론트가 `/reissue`로 받는다.

```java
response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.create(result.refreshToken()).toString());
response.sendRedirect(redirectUri);
```

### `OAuth2FailureHandler.onAuthenticationFailure()`

- 하는 일: 구글 쪽에서 실패하면 `?error=GOOGLE_LOGIN_FAILED_EXCEPTION`을 붙여 프론트로 보낸다.
- 왜: 없으면 스프링 기본값 `/login?error`로 가는데, 이 주소는 `denyAll`이라 사용자는 401만 보게 된다.

## 다른 사람이 쓰는 법 (프론트)

- 로그인 버튼: `{백엔드 주소}/oauth2/authorization/google`로 **페이지 이동**(axios 요청이 아님)
- `/oauth2/callback` 화면
  - `error`가 없으면 → `POST /api/public/auth/reissue` → 받은 Access Token으로 로그인 처리
  - `error`가 있으면 → 코드에 맞는 안내 (`GOOGLE_EMAIL_ALREADY_REGISTERED_EXCEPTION`: 이메일로 로그인 안내, `GOOGLE_LOGIN_FAILED_EXCEPTION`: 다시 시도 안내)
- 배포 서버 환경변수: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `OAUTH2_REDIRECT_URI`. 구글 콘솔 「승인된 리디렉션 URI」에 배포 백엔드의 `/login/oauth2/code/google`도 추가해야 한다.

## 헷갈리기 쉬운 것

- **`@Value`와 `@RequiredArgsConstructor`**: 롬복이 만든 생성자는 `@Value`를 붙여 주지 않는다. yml 값을 받는 핸들러는 생성자를 직접 쓴다.
- **`sendRedirect`**: 내용 대신 「이 주소로 가세요」(302 + `Location` 헤더)를 응답하는 것. 브라우저가 알아서 이동한다.
- **`.name()`**: enum 이름을 그대로 주소에 붙인다는 걸 고정한다. `toString()`이 바뀌어도 프론트가 받는 코드는 그대로다.

## 한계·다음 이슈

- 프론트 `/oauth2/callback` 화면은 아직 없다 (FE 이슈 필요).
- 쿠키가 `SameSite=Strict`라서 배포 때 프론트·백엔드 도메인이 다르면 다시 정해야 한다 (`RefreshTokenCookie` 주석).
- 테스트는 구글을 부를 수 없어, 구글 사용자 정보를 꾸며서 성공 핸들러에 직접 넣는다 (`GoogleLoginTest`).
