# #11 경로별 접근 권한과 CORS (SecurityConfig)

- 이슈: #11 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

API 경로만 보고 누구나 / 로그인한 사용자 / 관리자를 나누고, 프론트 개발 서버(`localhost:5173`)에서 API를 부를 수 있게 CORS를 열었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `global/config/SecurityConfig` — 경로별 접근 권한, 세션·폼 로그인·HTTP Basic·CSRF 끄기, 401·403, CORS |
| 설정 | `readme.cors.allowed-origins` — local `http://localhost:5173`, prod `CORS_ALLOWED_ORIGINS` (쉼표로 여러 개) |
| 테스트 | `SecurityConfigTest` — 경로별 401·403·통과, `/error` 허용, CORS 허용·거절 |

- 이후 바뀐 것: 401·403을 JSON으로 응답(#15에서 바뀜), Swagger 경로 허용(#17), 비밀번호 암호화 `PasswordEncoder` 빈(#19), JWT 필터 추가(#23 → [23-jwt-login.md](23-jwt-login.md))

## 흐름

```
요청 (브라우저면 Origin 헤더가 붙음)
 → CORS 검사: /api/** 요청의 Origin이 allowed-origins에 있나   (없으면 403)
 → JwtAuthenticationFilter: 토큰으로 누구인지 기록 (#23)
 → 경로 규칙 (위에서부터 처음 맞는 줄 하나만 적용)
      /api/public/**, /error              → 누구나
      /swagger-ui/**, /v3/api-docs/**     → 누구나 (#17)
      /api/admin/**                       → ADMIN만
      /api/**                             → 로그인한 사용자
      그 밖의 경로                          → 모두 거절
 → 통과 → 컨트롤러
   로그인 안 함 → 401 UNAUTHORIZED_EXCEPTION / 권한 부족 → 403 FORBIDDEN_EXCEPTION (JSON, #15)
```

- CORS(Cross-Origin Resource Sharing): 브라우저가 "다른 주소의 서버를 불러도 되나"를 서버에 묻고, 서버가 허락한 주소만 응답을 읽게 하는 규칙.

## 핵심 설정

### `authorizeHttpRequests()` 경로 규칙

- 하는 일: CONVENTION.md 「API 경로」 표대로 경로 앞부분만 보고 권한을 정한다.
- 왜: 컨트롤러마다 권한 코드를 붙이지 않고, 경로만 규칙대로 지으면 권한이 정해지게 하려고.

```java
.authorizeHttpRequests(auth -> auth.requestMatchers("/api/public/**", "/error").permitAll()
        .requestMatchers("/api/admin/**").hasRole("ADMIN")
        .requestMatchers("/api/**").authenticated()
        .anyRequest().denyAll())
```

### `/error` 허용

- 하는 일: 서버가 404·500 응답을 만들 때 내부에서 거치는 `/error` 경로를 열어 둔다.
- 왜: 막으면 공개 API의 404·500도 401로 바뀐다. 실제 서버에서 `/api/public/test`가 401로 나와서 찾았다 (MockMvc 테스트는 이 과정을 흉내 내지 않아 통과했었다).

### 세션·폼 로그인·HTTP Basic·CSRF 끄기

- 하는 일: 서버가 로그인 상태를 기억하지 않고(`STATELESS`), 스프링 기본 로그인 화면·팝업도 쓰지 않는다.
- 왜: 로그인은 토큰(JWT) 방식으로 갈 예정이라 (이슈 #11).
- CSRF: 로그인된 사용자의 브라우저를 속여 원치 않는 요청을 보내게 하는 공격. 스프링은 기본으로 이를 막는 토큰 검사를 켜 둔다.

```java
http.csrf(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
```

### `corsConfigurationSource()`

- 하는 일: `/api/**`에 대해 허용 주소(설정 파일 값)·메서드(GET·POST·PUT·PATCH·DELETE·OPTIONS)·모든 헤더·쿠키 포함을 허락한다.
- 왜: 프론트 주소가 local과 배포에서 달라서 코드가 아닌 설정 파일에서 받는다 (이슈 #11).

## 다른 사람이 쓰는 법

- **경로만 규칙대로 지으면 권한 검사는 자동이다**: 로그인 없이 쓰는 API는 `/api/public/...`, 관리자 API는 `/api/admin/...`, 나머지는 `/api/...`
- `/api`로 시작하지 않는 경로는 `/error`·Swagger 말고 전부 막힌다. 새 공개 경로가 필요하면 SecurityConfig를 고쳐야 한다 (`global/config`는 팀장만 수정).
- 로그인이 필요한 API 테스트: `@WithMockUser` (관리자는 `@WithMockUser(roles = "ADMIN")`)
- 배포 프론트 주소가 늘면 서버 환경변수 `CORS_ALLOWED_ORIGINS`에 쉼표로 추가한다.

## 헷갈리기 쉬운 것

- **규칙 순서가 중요하다**: 위에서부터 처음 맞는 줄만 적용된다. `/api/**`를 `/api/admin/**`보다 위에 두면 관리자 API가 로그인만 해도 열린다.
- **`hasRole("ADMIN")`**: 실제로는 `ROLE_ADMIN` 권한과 비교한다.
- **401 vs 403**: 401은 "누구인지 모름(로그인 안 함)", 403은 "누구인지는 아는데 권한이 없음".
- **CORS는 브라우저만 검사한다**: curl·Postman은 Origin을 안 보내면 CORS와 상관없이 호출된다.

## 한계·다음 이슈

- 이 PR 시점엔 로그인 기능이 없어서 `/api/**`는 항상 401이었다 → #23에서 JWT 로그인 추가
