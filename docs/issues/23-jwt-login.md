# #23 이메일 로그인과 JWT 인증

- 이슈: #23 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

이메일·비밀번호로 로그인하면 Access Token(15분)과 Refresh Token(14일)을 주고, 이후 요청은 Access Token으로 누구인지 확인한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/public/auth/login` — 로그인. 본문 `{ accessToken }` + Refresh Token은 쿠키 |
| API | `GET /api/members/me` — 내 정보 (토큰 필요) |
| 새 클래스 | `AuthService` — 회원 찾기 → 검증 → 토큰 2개 만들기 |
| 새 클래스 | `JwtProvider` — Access Token 만들기·검증 |
| 새 클래스 | `RefreshTokenStore` — Refresh Token 만들고 Redis에 저장 |
| 새 클래스 | `RefreshTokenCookie` — Refresh Token을 HttpOnly 쿠키로 만들기 |
| 새 클래스 | `JwtAuthenticationFilter` — 요청마다 토큰을 읽어 로그인한 사용자를 기록 |
| 새 클래스 | `LoginMember` — 로그인한 사용자 (회원 ID, 권한) |
| 바뀐 것 | `SecurityConfig` — JWT 필터를 경로 규칙 검사 앞에 끼워 넣음 |
| 바뀐 것 | `MemberService.getMember()` — 다른 도메인이 회원을 가져갈 때 쓰는 공용 메서드 |
| 설정 | `readme.jwt.*` (만료 시간), `JWT_SECRET` (서명 키, `.env`) |

## 흐름

### 로그인

```
POST /api/public/auth/login {email, password}
 → AuthController.login()
 → AuthService.login()
      ① 이메일로 회원 찾기                         (없으면 401 LOGIN_FAILED_EXCEPTION)
      ② validateLoginable(): 비번 있음·일치·탈퇴 안 함 (아니면 401 LOGIN_FAILED_EXCEPTION)
      ③ JwtProvider로 Access Token 만들기
      ④ RefreshTokenStore로 Refresh Token 만들고 Redis에 저장
      → LoginResult(accessToken, refreshToken) 리턴
 → 응답: 본문 {accessToken} + Set-Cookie: refreshToken
```

### 로그인한 뒤 API 호출

```
요청 헤더 Authorization: Bearer <Access Token>
 → JwtAuthenticationFilter
      헤더에서 토큰 꺼내기 → JwtProvider.parseAccessToken()으로 검증
      ├ 올바름 → LoginMember를 SecurityContext에 저장
      └ 없음·위조·만료 → 아무것도 저장하지 않고 통과
 → SecurityConfig 경로 규칙  (저장된 사용자가 없으면 401, 권한 부족하면 403)
 → 컨트롤러: @AuthenticationPrincipal LoginMember
```

- SecurityContext: 이번 요청을 보낸 사람이 누구인지 적어 두는 곳.
- 필터는 **누구인지 적어 두기만** 하고 막지 않는다. 막는 건 경로 규칙이 한다. 그래서 `/api/public/**`은 토큰 없이도 통과한다.

## 핵심 메서드

### `AuthService.validateLoginable()`

- 하는 일: 비밀번호가 있고, 맞고, 탈퇴하지 않았는지 확인한다.
- 왜: 이메일 없음·비번 틀림·탈퇴를 모두 같은 예외로 응답한다. 구분해서 알려 주면 남이 가입된 이메일을 알아낼 수 있다.

```java
boolean passwordMatches =
        member.getPassword() != null && passwordEncoder.matches(rawPassword, member.getPassword());
if (!passwordMatches || member.isDeleted()) {
    throw new BusinessException(ErrorCode.LOGIN_FAILED_EXCEPTION);
}
```

- `getPassword() != null`: 나중에 생길 소셜 로그인 회원은 비밀번호가 없다.
- `matches()`: DB에는 암호화된 비밀번호가 있어서 `equals`로 비교할 수 없다.

### `JwtProvider.createAccessToken()` / `parseAccessToken()`

- 하는 일: 회원 ID(`sub`)와 권한(`role`)만 담아 서명한 토큰을 만들고, 서명·만료를 확인해 `LoginMember`로 되돌린다.
- 왜: Access Token은 서버에 저장하지 않는다. 서명만 확인하면 되니 요청마다 DB·Redis를 보지 않아도 된다.

```java
Claims claims = Jwts.parser().verifyWith(secretKey).build()
        .parseSignedClaims(token)   // 서명이 틀리거나 만료되면 JwtException
        .getPayload();
return new LoginMember(Long.valueOf(claims.getSubject()), role);
```

### `RefreshTokenStore.createRefreshToken()`

- 하는 일: 임의 32바이트 문자열을 만들어 Redis에 `refresh_token:{토큰}` = 회원 ID로 14일 저장한다.
- 왜: Refresh Token은 서버(Redis)에 적어 두므로, 로그아웃할 때 지우면 바로 못 쓰게 된다. JWT일 필요가 없다.

### `JwtAuthenticationFilter.doFilterInternal()`

- 하는 일: 토큰이 올바르면 인증 객체를 만들어 SecurityContext에 저장하고, 항상 다음 필터로 넘긴다.
- 왜 `"ROLE_"`을 붙이나: `hasRole("ADMIN")`은 `ROLE_ADMIN`과 비교한다.

```java
UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
        loginMember, null, List.of(new SimpleGrantedAuthority("ROLE_" + loginMember.role())));
SecurityContextHolder.getContext().setAuthentication(authentication);
```

## 다른 사람이 쓰는 법

```java
@GetMapping("/...")
public ResponseEntity<...> 메서드(@AuthenticationPrincipal LoginMember loginMember) {
    Long memberId = loginMember.memberId();
}
```

- 회원 엔티티가 필요하면 `memberService.getMember(memberId)`를 쓴다. 탈퇴 회원을 걸러 준다. `MemberRepository`를 직접 부르지 않는다.
- 경로만 규칙대로 쓰면 토큰 검사는 자동이다: 비로그인 `/api/public/**`, 로그인 `/api/**`, 관리자 `/api/admin/**`
- Swagger: 가입 → 로그인 → 응답의 `accessToken`을 **Authorize**에 붙여 넣기 (15분 유효)
- 로컬은 `JWT_SECRET`을 비워 둬도 개발용 키로 돌아간다. prod는 환경변수가 없으면 서버가 뜨지 않는다.

## 헷갈리기 쉬운 것

- **record** (`LoginResult`, `LoginResponse`, `LoginMember`): 값을 담아 전달만 하는 클래스. 필드는 바꿀 수 없고, `get` 없이 `result.accessToken()`으로 꺼낸다.
- **`LoginResult` vs `LoginResponse`**: 서비스는 토큰 2개(`LoginResult`)를 넘기고, 컨트롤러는 Access Token만 본문(`LoginResponse`)에, Refresh Token은 쿠키에 담는다.
- **`doFilterInternal`은 누가 부르나**: 부모 `OncePerRequestFilter`의 `doFilter()`가 "이 요청에서 처음인가"를 확인한 뒤 부른다.
- **`filterChain.doFilter()`는 리턴이 아니다**: 다음 필터로 넘기는 것. 빼먹으면 요청이 멈춘다.
- **필터에 `@Component`가 없는 이유**: 붙이면 스프링이 일반 필터로도 등록해 한 요청에 두 번 돌 수 있다. `SecurityConfig`에서 `new`로 만든다.
- **Refresh Token 쿠키 옵션**: `HttpOnly`(JS가 못 읽음), `Secure`(HTTPS만), `SameSite=Strict`(다른 사이트 요청엔 안 붙음), `Path=/api/public/auth`(재발급·로그아웃 요청에만 붙음)

## 한계·다음 이슈

- 탈퇴해도 이미 받은 Access Token은 최대 15분 동안 쓸 수 있다.
- Refresh Token은 저장만 하고 아직 쓰는 곳이 없다.
- 다음: 토큰 재발급·로그아웃 → 로그인 실패 잠금 → 구글 로그인
