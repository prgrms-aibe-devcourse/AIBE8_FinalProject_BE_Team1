# #119 내 정보 응답에 가입 방식이 없어 구글 회원을 구분할 수 없다

- 이슈: #119 · 담당: 영서 · 작성일: 2026-12-10

## 한 줄 요약

회원 응답(`MemberResponse`)에 가입 방식 `signInMethod`(`EMAIL` / `GOOGLE`)를 실었다. 프론트가 `(Email)`/`(Google)` 표시와 탈퇴 비밀번호 칸을 나눌 수 있다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 enum | `SignInMethod` — `EMAIL`, `GOOGLE` |
| 새 메서드 | `Member.getSignInMethod()` — `googleId`가 있으면 `GOOGLE`, 없으면 `EMAIL` |
| 바뀐 것 | `MemberResponse`에 `signInMethod`, `MemberMapper.toResponse()`가 채운다 |
| API | 회원 응답을 쓰는 곳 모두: `POST /api/public/auth/signup`, `GET /api/members/me`, `PATCH /api/members/me/nickname` |
| 테스트 | 이메일 가입 응답 `EMAIL`(`AuthControllerTest`), 구글 회원 `GOOGLE`(`GoogleLoginTest`) |

## 흐름

```
GET /api/members/me → MemberController.getMyInfo()
     → MemberService.getMyInfo() → MemberMapper.toResponse(member)
          member.getSignInMethod(): googleId != null ? GOOGLE : EMAIL
     → { id, email, nickname, friendCode, role, signInMethod }
```

## 핵심 메서드

### `Member.getSignInMethod()`

- 하는 일: 회원 자신의 `googleId`를 보고 가입 방식을 돌려준다. 인자가 없다 (`isDeleted()`가 `deletedAt`을 보는 것과 같다).
- 왜 DB 칸을 늘리지 않나: 구글로 가입하면 `createByGoogle()`이 `googleId`를 채우고, 이메일 가입은 비워 둔다. 이미 있는 값으로 알 수 있으니 같은 뜻의 칸을 하나 더 두면 둘이 어긋날 수 있다.

```java
public SignInMethod getSignInMethod() {
    return googleId != null ? SignInMethod.GOOGLE : SignInMethod.EMAIL;
}
```

## 다른 사람이 쓰는 법

- 프론트: `signInMethod === 'GOOGLE'`이면 탈퇴 때 비밀번호 없이 본문 없는 `DELETE /api/members/me` (구글 회원은 서버가 비밀번호를 확인하지 않는다). FE #141.

## 한계·다음 이슈

- 탈퇴 2주 뒤 `clearPersonalInfo()`가 `googleId`를 비우면 `EMAIL`로 계산된다. 그 회원은 로그인·조회가 안 되므로 화면에 나올 일은 없다.
