# #41 이메일·닉네임 중복 확인 API

- 이슈: #41 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

가입 화면에서 입력칸을 벗어날 때 이메일·닉네임을 쓸 수 있는지 `{ "available": true/false }`로 알려 준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/auth/check-email?email=` |
| API | `GET /api/public/auth/check-nickname?nickname=` |
| 새 DTO | `EmailCheckRequest`, `NicknameCheckRequest` (쿼리 파라미터를 받는 그릇), `AvailabilityResponse` |
| 바뀐 것 | `MemberService` — `checkEmail()`, `checkNickname()` |

## 흐름

```
GET /api/public/auth/check-email?email= Test@Readme.com
 → AuthController.checkEmail(@Valid @ModelAttribute EmailCheckRequest)
      setEmail()에서 공백 제거·소문자 → "test@readme.com"
      @Email·@NotBlank 검사                    (틀리면 400 INVALID_INPUT_EXCEPTION, errors.email)
 → MemberService.checkEmail() → existsByEmail
 → 200 { "available": false }
```

## 핵심 메서드

### `@ModelAttribute` + 요청 DTO

- 하는 일: 쿼리 파라미터 `?email=`을 DTO의 setter로 받아, 가입(`SignupRequest`)과 같은 방식으로 다듬고 검사한다.
- 왜 `@RequestParam`이 아닌가: setter에서 공백·대소문자를 먼저 다듬은 뒤 검사해야 가입 API와 결과가 같다. 실패 응답도 가입처럼 `errors`에 필드별 메시지가 담긴다.

```java
@GetMapping("/check-email")
public ResponseEntity<AvailabilityResponse> checkEmail(@Valid @ModelAttribute EmailCheckRequest request) {
    return ResponseEntity.ok(memberService.checkEmail(request.getEmail()));
}
```

### `MemberService.checkEmail()` / `checkNickname()`

- 하는 일: DB에 이미 있으면 `available: false`.
- 탈퇴 후 2주가 안 지난 회원은 아직 이메일·닉네임을 갖고 있어서 자동으로 `false`가 된다. 2주가 지나면 비운다(회원 탈퇴 이슈에서).

## 헷갈리기 쉬운 것

### 값을 받는 방법: GET은 주소, POST는 본문

| | 값이 어디 있나 | 받는 방법 |
| --- | --- | --- |
| POST 가입 | 요청 **본문**(JSON) `{"email": "..."}` | `@RequestBody` |
| GET 중복 확인 | **주소 뒤** `?email=...` | `@RequestParam` 또는 `@ModelAttribute` |

```java
// ① @RequestParam: 값 하나를 바로 String으로
public ... checkEmail(@RequestParam String email)

// ② @ModelAttribute: 값을 DTO의 setter로 채움 ← 이 이슈에서 쓴 것
public ... checkEmail(@Valid @ModelAttribute EmailCheckRequest request)
```

- ②를 고른 이유: 가입(`SignupRequest`)과 똑같이 setter에서 다듬고(공백·소문자), `@Email`·`@Size`로 검사하고, 실패하면 같은 모양(`errors.email`)으로 400을 주려고.

### `available`은 "써도 되나?" — 그래서 `!`로 뒤집는다

```java
return new AvailabilityResponse(!memberRepository.existsByEmail(email));
```

| DB에 있나? `existsByEmail` | `!`로 뒤집으면 | 응답 |
| --- | --- | --- |
| 있음 → `true` | `false` | `{ "available": false }` 못 씀 |
| 없음 → `false` | `true` | `{ "available": true }` 써도 됨 |

- `AvailabilityResponse`는 검사하는 클래스가 아니라 **결과를 담아 보내는 그릇**(record)이다. 검사는 `existsByEmail`이 한다.
- 탈퇴 후 2주 안 회원이 `false`가 되는 건 목적이 아니라 결과다. 그 기간에는 이메일이 DB에 남아 있어서 "있음"이 된다.

### 객체를 리턴하면 JSON이 나간다

```
MemberService:    return new AvailabilityResponse(false);   ← 자바 객체
AuthController:   return ResponseEntity.ok(그 객체);         ← "200 + 이 객체를 본문으로"
스프링(Jackson):   AvailabilityResponse(available=false) → {"available":false}
프론트가 받는 것:   HTTP 200, {"available":false}
```

- record의 필드 이름이 그대로 JSON 키가 된다 (`available`).
- Jackson: 스프링에 들어 있는 객체 ↔ JSON 변환기. `@RequestBody`로 받을 때는 반대로 JSON → 객체.

### 그 밖에

- **화면 안내용이다**: 여기서 `true`여도 가입하는 순간 다른 사람이 먼저 가입할 수 있다. 가입 API가 다시 검사한다.

## 한계·다음 이슈

- 금칙어 닉네임도 `false`가 되게 하는 건 다음 이슈(#31)에서 한다.
