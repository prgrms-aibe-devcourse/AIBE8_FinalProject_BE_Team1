# #52 비밀번호 변경

- 이슈: #52 · 담당: 영서 · 작성일: 2026-12-07

## 한 줄 요약

`PATCH /api/members/me/password`로 현재 비밀번호를 확인하고 새 비밀번호로 바꾼다. 바꾸면 모든 기기에서 로그아웃된다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `PATCH /api/members/me/password` `{ currentPassword, newPassword }` → 204 + 쿠키 만료 |
| 새 DTO | `PasswordChangeRequest` |
| 새 어노테이션 | `@PasswordRule` — 가입과 변경이 같은 비밀번호 규칙(8~64자, 영문·숫자·특수기호)을 쓴다. `SignupRequest`도 이걸로 바꿈 |
| 바뀐 것 | `Member.changePassword()` / `MemberService.changePassword()` |
| 에러 | `PASSWORD_NOT_SET_EXCEPTION` (400), `PASSWORD_MISMATCH_EXCEPTION` (401), 5번 틀리면 `LOGIN_LOCKED_EXCEPTION` (423) |

## 흐름

```
PATCH /api/members/me/password  {currentPassword, newPassword}   (Access Token 필요)
 → PasswordChangeRequest: 새 비밀번호 규칙 검사           (아니면 400 errors.newPassword)
 → MemberService.changePassword()
      ① 회원 찾기 (getMember)
      ② 비밀번호가 없다(구글로만 가입)?  → 400 PASSWORD_NOT_SET_EXCEPTION
      ③ 현재 비밀번호 확인                → 틀리면 401 PASSWORD_MISMATCH_EXCEPTION,
         AuthService.validatePassword        5번째부터 423 LOGIN_LOCKED_EXCEPTION (로그인과 같은 횟수)
      ④ 새 비밀번호를 암호화해서 저장
      ⑤ RefreshTokenStore.deleteAll() → 모든 기기 로그아웃
 → 204 + Set-Cookie: refreshToken=; Max-Age=0
```

## 핵심 메서드

### `@PasswordRule`

- 하는 일: `@NotBlank`·`@Size`·`@Pattern` 세 개를 하나로 묶은 어노테이션. 필드에 `@PasswordRule` 하나만 붙이면 된다.
- 왜: 가입과 비밀번호 변경의 규칙이 같다. 두 곳에 따로 적으면 한쪽만 고치는 실수가 생긴다.
- 왜 `@ReportAsSingleViolation`: 세 규칙은 검사 순서가 정해져 있지 않다. 여러 개를 어기면 응답에 어느 메시지가 담길지 매번 달라지므로, 어느 규칙을 어겨도 `message()` 하나로 응답한다.

```java
@NotBlank
@Size(min = 8, max = 64)
@Pattern(regexp = "...")
@ReportAsSingleViolation        // 어느 규칙을 어겨도 아래 message 하나로 응답
@Constraint(validatedBy = {})   // 직접 검사하는 클래스 없이, 위에 붙은 어노테이션들로만 검사
public @interface PasswordRule {
    String message() default "비밀번호는 8~64자이며 영문, 숫자, 특수기호를 모두 넣어 주세요.";
    ...
}
```

### `MemberService.changePassword()`

- 하는 일: 현재 비밀번호를 확인하고 새 비밀번호로 바꾼 뒤 모든 기기를 로그아웃시킨다.
- 왜 탈퇴와 같은 `AuthService.validatePassword()`를 쓰나: 틀린 횟수를 로그인과 함께 세야, Access Token을 훔친 사람이 비밀번호 변경 API로 비밀번호를 계속 맞혀 보는 걸 막을 수 있다.

## 헷갈리기 쉬운 것

- **`noRollbackFor = BusinessException.class`**: 현재 비밀번호가 틀려 예외가 나도 실패 횟수는 저장돼야 한다. 탈퇴(#46)와 같은 이유.
- **바꾼 직후 Access Token**: 서버에 저장하지 않아서 최대 15분 남는다. Refresh Token은 모두 지워서 재발급은 안 된다.

## 한계·다음 이슈

- 새 비밀번호가 현재 비밀번호와 같아도 막지 않는다.
- 비밀번호를 잊었을 때 재설정(이메일 인증)은 따로 만든다.
