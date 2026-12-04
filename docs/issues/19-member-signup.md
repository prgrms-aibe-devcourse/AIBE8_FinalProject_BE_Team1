# #19 이메일 회원가입

- 이슈: #19 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

이메일·비밀번호·닉네임으로 가입하는 API와, 로그인의 바탕이 되는 `Member` 엔티티를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/public/auth/signup` — 회원가입. 201 + `{ id, email, nickname, friendCode, role }` (비밀번호 없음) |
| 새 클래스 | `Member` — ERD `member` 컬럼 전부. `BaseEntity` 상속, `createByEmail()`로 생성 |
| 새 클래스 | `MemberRole` — `USER` / `ADMIN` |
| 새 클래스 | `MemberService` — 중복 확인 → 비밀번호 암호화 → 친구 코드 → 저장 |
| 새 클래스 | `AuthController`, `MemberRepository`, `MemberMapper` |
| 새 DTO | `SignupRequest`(입력값 검증), `MemberResponse`(record) |
| 바뀐 것 | `SecurityConfig` — `PasswordEncoder`(BCrypt) Bean 추가 |
| 바뀐 것 | `ErrorCode` — `DUPLICATE_EMAIL_EXCEPTION`, `DUPLICATE_NICKNAME_EXCEPTION` (둘 다 409) |
| 테스트 | `AuthControllerTest` 6개 — 성공·이메일 중복·닉네임 중복·비밀번호 규칙·닉네임 길이·이메일 형식 |

## 흐름

```
POST /api/public/auth/signup {email, password, nickname}
 → JSON을 SignupRequest로 바꿀 때 setter가 다듬기: 이메일 공백 제거·소문자, 닉네임 공백 제거
 → AuthController.signup()  @Valid 입력값 검증
      (형식·길이·비밀번호 규칙 위반 → 400 INVALID_INPUT_EXCEPTION + errors.{필드})
 → MemberService.createMember()
      ① validateNewEmail()     (이미 있음 → 409 DUPLICATE_EMAIL_EXCEPTION)
      ② validateNewNickname()  (이미 있음 → 409 DUPLICATE_NICKNAME_EXCEPTION)
      ③ passwordEncoder.encode()로 비밀번호 암호화
      ④ createFriendCode()로 친구 코드 만들기 (겹치면 다시)
      ⑤ Member.createByEmail() → memberRepository.save()
 → MemberMapper.toResponse() → 201 Created + MemberResponse
```

- `/api/public/**` 경로라 로그인 없이 호출된다. Swagger에서도 `@SecurityRequirements`로 자물쇠를 뺐다.

## 핵심 메서드

### `MemberService.createMember()`

- 하는 일: 이메일·닉네임 중복을 먼저 확인하고, 비밀번호를 암호화해 회원을 저장한다.
- 왜 저장 전에 `exists`로 확인하나: DB 에러(409) 대신 `DUPLICATE_EMAIL_EXCEPTION`처럼 무엇이 겹쳤는지 알 수 있는 응답을 주기 위해. 동시에 가입하는 경우는 DB `unique`가 막는다.

```java
validateNewEmail(request.getEmail());
validateNewNickname(request.getNickname());
Member member = Member.createByEmail(
        request.getEmail(), passwordEncoder.encode(request.getPassword()), request.getNickname(), createFriendCode());
return memberMapper.toResponse(memberRepository.save(member));
```

- BCrypt(비밀번호를 되돌릴 수 없게 바꾸는 방식. 같은 비밀번호도 매번 다른 값이 된다): DB에는 `$2a$10$...` 모양으로 저장된다.

### `MemberService.createFriendCode()`

- 하는 일: 영문 대문자+숫자 중에서 8글자를 뽑고, DB에 이미 있으면 다시 뽑는다.
- 왜: 친구 요청을 보낼 때 입력하는 코드라 겹치면 안 된다 (이슈 완료 조건). `SecureRandom`은 일반 `Random`과 달리 다음 값을 추측할 수 없어서, 남의 친구 코드를 맞히기 어렵다.

```java
do {
    // FRIEND_CODE_CHARACTERS에서 FRIEND_CODE_LENGTH(8)글자 뽑기
    friendCode = builder.toString();
} while (memberRepository.existsByFriendCode(friendCode));
```

### `SignupRequest` (검증 + setter)

- 하는 일: 입력값 규칙을 어노테이션으로 걸고, setter에서 이메일·닉네임을 다듬는다.
- 왜 비밀번호 최대 64자: BCrypt는 72바이트까지만 쓴다. 넘는 부분은 무시돼서 최대 길이를 둔다.
- 왜 이메일을 소문자로: `A@a.com`과 `a@a.com`이 서로 다른 회원으로 가입되는 것을 막기 위해.

```java
@Size(min = 8, max = 64, message = "비밀번호는 8자 이상 64자 이하로 입력해 주세요.")
@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s]).*$", ...)  // 영문·숫자·특수기호 각각 하나 이상
public void setEmail(String email) { this.email = email == null ? null : email.trim().toLowerCase(); }
```

### `Member.createByEmail()`

- 하는 일: 이메일 가입 회원을 만든다. 권한은 항상 `USER`. 비밀번호는 암호화한 값(`encodedPassword`)을 받는다.
- 왜 `@Setter` 없이 정적 메서드로: 아무 데서나 값을 바꾸지 못하게 하고, "이메일 가입 회원"처럼 만드는 방법을 이름으로 드러내기 위해.

## 다른 사람이 쓰는 법

- 회원 엔티티가 필요하면 `memberService.getMember(memberId)`를 쓴다. 탈퇴 회원을 걸러 준다 (#23에서 추가됨). `MemberRepository`를 직접 부르지 않는다.
- 응답에는 엔티티 대신 `MemberMapper.toResponse()`로 만든 `MemberResponse`를 쓴다.
- 비밀번호를 비교할 때는 `PasswordEncoder.matches()`를 쓴다 (`equals` 불가). 예: #23 `AuthService.validateLoginable()`

## 헷갈리기 쉬운 것

- **`@Valid`보다 setter가 먼저**: JSON을 `SignupRequest`로 바꿀 때 setter가 불리므로, `" 영서 "`는 공백이 지워진 `"영서"`로 길이 검사를 받는다.
- **`@Pattern`의 `(?=...)`**: "뒤 어딘가에 이게 있다"만 확인하는 조건. 세 개를 이어 붙여 영문·숫자·특수기호(공백 제외)가 모두 있는지 본다.
- **동시에 같은 이메일로 가입하면**: 둘 다 `exists` 검사를 통과할 수 있다. 그때는 DB `unique` 제약이 막고 `GlobalExceptionHandler`가 409 `DATA_CONFLICT_EXCEPTION`으로 응답한다.
- **`role` 컬럼의 `columnDefinition = "varchar(20)"`**: 없으면 MySQL `ENUM` 타입으로 만들어진다. 자세한 건 #21.
- **`@Transactional(readOnly = true)` + 메서드 `@Transactional`**: 클래스 기본은 읽기 전용, 저장하는 `createMember()`만 쓰기 가능으로 덮어쓴다.

## 한계·다음 이슈

- `googleId`, `nicknameUpdatedAt`, `loginFailCount`, `lockedUntil` 컬럼은 만들어만 두고 아직 쓰지 않는다.
- 다음: 로그인·JWT(#23) → 로그인 실패 잠금 → 구글 로그인
