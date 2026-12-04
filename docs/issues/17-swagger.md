# #17 Swagger로 API 문서 화면 추가

- 이슈: #17 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

컨트롤러를 만들면 API 문서가 자동으로 생기고, 브라우저에서 바로 호출해 볼 수 있는 Swagger 화면을 붙였다. (local에서만, prod는 끔)

## 한 일

| 종류 | 내용 |
| --- | --- |
| 라이브러리 | `springdoc-openapi-starter-webmvc-ui:3.2.1` — 컨트롤러를 읽어 문서를 만들어 줌 |
| 새 클래스 | `SwaggerConfig` — 문서 제목 "README API", 모든 API에 JWT 입력(Authorize 버튼)을 기본으로 붙임 |
| 바뀐 것 | `SecurityConfig` — `/swagger-ui/**`, `/v3/api-docs/**`를 로그인 없이 허용 |
| 설정 | `application-prod.yml` — `springdoc.api-docs.enabled: false`, `springdoc.swagger-ui.enabled: false` |
| 문서 | `BACKEND.md` 「API 문서 (Swagger)」 — 주소, Authorize 사용법, `@SecurityRequirements` 붙이는 법 |
| 테스트 | `SecurityConfigTest` — Swagger 문서는 로그인 없이 열린다 |

## 흐름

```
브라우저 → GET /swagger-ui/index.html
 → SecurityConfig 경로 규칙: /swagger-ui/**, /v3/api-docs/** 는 permitAll (로그인 없이 통과)
 → Swagger 화면이 GET /v3/api-docs 를 불러옴
      springdoc이 컨트롤러(@RestController)를 읽어 OpenAPI JSON을 만든다
      + SwaggerConfig.openAPI()의 제목·bearerAuth 설정을 합친다
 → 화면에 API 목록 + 오른쪽 위 Authorize 버튼

prod 프로필 → springdoc이 꺼져 있어 두 경로 모두 404
```

- OpenAPI(API 목록·요청·응답 모양을 정해진 JSON 형식으로 적은 명세): `/v3/api-docs`가 이것, Swagger 화면은 이 JSON을 보기 좋게 그려 준다.

## 핵심 메서드

### `SwaggerConfig.openAPI()`

- 하는 일: `bearerAuth`라는 토큰 입력 방식(HTTP Bearer, JWT)을 등록하고, 모든 API에 기본으로 붙인다. 그래서 모든 API 옆에 자물쇠가 표시되고 Authorize 버튼이 생긴다.
- 왜 기본으로 모두 붙이나: 대부분의 API가 로그인이 필요하다. 공개 API만 `@SecurityRequirements`로 빼는 쪽이 적게 쓴다.

```java
.components(new Components().addSecuritySchemes(BEARER_AUTH,
        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
.addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));  // 모든 API에 자물쇠
```

### `SecurityConfig.securityFilterChain()` (추가한 부분)

- 하는 일: 문서 화면과 문서 JSON 경로를 로그인 없이 연다.
- 왜: 이 경로는 `/api/public/**`가 아니라서, 허용하지 않으면 다른 경로처럼 로그인이 필요해(401) 문서를 볼 수 없다.

```java
// Swagger 문서 화면. prod에서는 application-prod.yml에서 문서 자체를 끈다
.requestMatchers("/swagger-ui/**", "/v3/api-docs/**")
.permitAll()
```

- prod에서는 경로는 열려 있어도 springdoc이 꺼져 있어 404가 난다.
- 왜 prod에서 끄나: 배포 서버의 API 목록을 외부에 공개하지 않기 위해.

## 다른 사람이 쓰는 법

- 서버를 켜고 <http://localhost:8080/swagger-ui/index.html>을 연다. 컨트롤러를 만들면 따로 할 일 없이 문서에 나온다.
- 로그인 없이 쓰는 API(`/api/public/**`)는 메서드에 `@SecurityRequirements`를 붙여 자물쇠를 뺀다. 예: `AuthController.signup()`, `login()`

```java
@SecurityRequirements
@PostMapping("/signup")
public ResponseEntity<MemberResponse> signup(@Valid @RequestBody SignupRequest request) { ... }
```

- 로그인이 필요한 API 시험하기 (#23에서 로그인 API가 생겨 실제로 쓸 수 있게 됨): `POST /api/public/auth/signup`으로 가입 → `POST /api/public/auth/login` 응답의 `accessToken` 복사 → **Authorize**에 붙여 넣기 (15분 유효)
- API 설명은 `@Operation(summary = "...")`로 적는다.

## 헷갈리기 쉬운 것

- **자물쇠 표시 ≠ 실제 허용**: `@SecurityRequirements`는 문서의 자물쇠만 뺀다. 진짜로 로그인 없이 통과시키는 건 `SecurityConfig`의 경로 규칙(`/api/public/**`)이다. 경로를 틀리게 쓰면 자물쇠가 없어도 401이 난다.
- **`@SecurityRequirements`(복수형)**: 괄호 안이 비어 있으면 "이 API엔 보안 요구가 없음"이라는 뜻이다. 단수형 `@SecurityRequirement`와 다르다.

## 한계·다음 이슈

- prod에는 문서가 없으므로, 프론트는 local 서버를 켜서 확인한다.
