# #84 Swagger 어노테이션을 컨트롤러에서 문서 인터페이스로 분리

- 이슈: #84 · 담당: 영서 · 작성일: 2026-12-08

## 한 줄 요약

Swagger 어노테이션을 컨트롤러별 `~ControllerDocs` 인터페이스로 옮겨 컨트롤러에는 요청 처리 코드만 남기고, 이 방식을 팀 규칙으로 적었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 인터페이스 | `AuthControllerDocs` · `MemberControllerDocs` — 메서드마다 `@Operation`, 공개 API는 `@SecurityRequirements` |
| 바뀐 것 | `AuthController` · `MemberController`(dev에 들어온 비밀번호 변경 포함) — Swagger 어노테이션을 빼고 Docs 인터페이스를 `implements`, 메서드에 `@Override` |
| 새 테스트 | `SwaggerConfigTest` — Docs 인터페이스의 설명과 자물쇠가 문서에 그대로 나오는지 |
| 규칙 | `CONVENTION.md` 패키지 구조 · API 경로, `BACKEND.md` API 문서, `CLAUDE.md` 구조. 이름은 `컨트롤러 이름 + Docs`로 정했다 |

## 흐름

```
GET /v3/api-docs
 → springdoc이 컨트롤러(@RestController)의 매핑을 읽는다
 → 메서드에 Swagger 어노테이션이 없으면 그 컨트롤러가 구현한 인터페이스의 같은 메서드에서 찾는다
      AuthController.signup()  →  AuthControllerDocs.signup()의 @Operation · @SecurityRequirements
 → 문서에 설명과 자물쇠가 전과 똑같이 나온다
```

## 핵심 메서드

### `AuthControllerDocs`

- 하는 일: 컨트롤러 메서드와 같은 모양의 메서드를 선언하고 Swagger 어노테이션만 붙인다.
- 왜: API가 늘수록 메서드마다 붙은 설명 때문에 컨트롤러가 길어져서, 요청 처리 코드가 한눈에 안 보인다.

```java
public interface AuthControllerDocs {

    @Operation(summary = "이메일 회원가입")
    @SecurityRequirements
    ResponseEntity<MemberResponse> signup(SignupRequest request);
}
```

### `AuthController`

- 하는 일: Docs 인터페이스를 구현하고 매핑 · 검증 · 요청 처리만 둔다.

```java
public class AuthController implements AuthControllerDocs {

    @Override
    @PostMapping("/signup")
    public ResponseEntity<MemberResponse> signup(@Valid @RequestBody SignupRequest request) { ... }
}
```

## 다른 사람이 쓰는 법

- 컨트롤러를 만들면 같은 패키지에 `~ControllerDocs` 인터페이스를 같이 만들고 Swagger 어노테이션은 거기에만 붙인다.
- `@GetMapping` 같은 매핑, `@Valid`, `@RequestBody` · `@AuthenticationPrincipal` 같은 파라미터 어노테이션은 컨트롤러에 남긴다.
- 이름은 컨트롤러 이름 뒤에 `Docs`를 붙인다. `~Api`처럼 다른 이름은 쓰지 않는다. 이름만 보고 어느 컨트롤러의 문서인지 알 수 있게 하려는 것이다.
- 컨트롤러 메서드에는 `@Override`를 붙인다. 이름이나 파라미터가 Docs와 달라지면 컴파일 오류가 나서 문서가 빠지는 걸 바로 알 수 있다.

## 헷갈리기 쉬운 것

- **인터페이스에 붙인 어노테이션이 왜 적용되나**: springdoc은 컨트롤러 메서드에서 Swagger 어노테이션을 못 찾으면 구현한 인터페이스의 같은 메서드에서 찾는다. 자바 기본 동작이 아니라 springdoc이 찾아 주는 것이다.
- **Docs에 메서드를 빠뜨리면**: 컨트롤러에 `@Override` 없이 메서드만 있으면 오류 없이 설명만 빠진다. 그래서 `@Override`를 꼭 붙인다.

## 확인 결과

- 옮기기 전(dev)과 후의 `/v3/api-docs` JSON 전체를 비교했고 똑같았다. (경로 9개, API 10개)
- 그 사이 dev에 비밀번호 변경(#75)과 Hacker News 조회(#82)가 머지되어 `MemberController`가 충돌했다. dev를 merge하고 비밀번호 변경의 `@Operation`도 `MemberControllerDocs`로 옮겼다.
- `./gradlew build` 통과.

## 한계·다음 이슈

- #82에서 `HnItemController`의 문서를 `HnItemApi`라는 이름으로 먼저 분리했다. 규칙과 이름이 달라서 담당자(지웅)가 `HnItemControllerDocs`로 바꾼다. 이 PR에서는 건드리지 않았다.
