# #50 닉네임 변경

- 이슈: #50 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

`PATCH /api/members/me/nickname`으로 닉네임을 바꾼다. 일주일에 한 번, 가입 후 첫 변경은 바로 가능하다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `PATCH /api/members/me/nickname` `{ "nickname" }` → 200 `MemberResponse` |
| 새 DTO | `NicknameChangeRequest` (공백 제거, 2~10자) |
| 바뀐 것 | `Member` — `canChangeNickname()`, `getNicknameChangeableAt()`, `changeNickname()` |
| 바뀐 것 | `MemberService.changeNickname()` — 가입과 같은 `validateNewNickname()`(금칙어·중복) 재사용 |
| 에러 | `NICKNAME_CHANGE_TOO_SOON_EXCEPTION` (429) + `errors.changeableAt` |

## 흐름

```
PATCH /api/members/me/nickname {nickname: " 새닉 "}   (Access Token 필요)
 → NicknameChangeRequest: 공백 제거, 2~10자              (아니면 400 errors.nickname)
 → MemberService.changeNickname()
      ① 지금과 같은 닉네임? → 아무것도 안 바꾸고 200
      ② 바꾼 지 7일 안?    → 429 + errors.changeableAt   (nicknameUpdatedAt이 NULL이면 통과)
      ③ 금칙어?            → 400 BANNED_NICKNAME_EXCEPTION
      ④ 다른 사람이 쓰나?  → 409 DUPLICATE_NICKNAME_EXCEPTION
      ⑤ nickname, nicknameUpdatedAt = 지금
 → 200 내 정보
```

## 핵심 메서드

### `Member.canChangeNickname()`

- 하는 일: 마지막으로 바꾼 시각 + 7일이 지났는지 본다. 한 번도 안 바꿨으면(`NULL`) 바로 가능.
- 왜 가입 시각이 아니라 NULL로: 가입할 때 정한 닉네임은 "바꾼 것"이 아니라서, 가입하자마자 한 번은 고칠 수 있게. 구글 가입 회원은 자동 생성 닉네임을 바로 바꿀 수 있어야 한다.

```java
LocalDateTime changeableAt = getNicknameChangeableAt();   // nicknameUpdatedAt + 7일, 없으면 null
return changeableAt == null || !now.isBefore(changeableAt);
```

### 같은 닉네임이면 바꾸지 않음

- 왜: 저장 버튼을 그냥 눌러도 7일 제한이 시작되면 안 된다. 그리고 내 닉네임은 DB에 있으니 중복 검사에서 409가 나 버린다.

## 헷갈리기 쉬운 것

- **429 Too Many Requests**: "너무 자주 요청했다"는 뜻. 노션 API 명세에 정해 둔 코드다.
- **검사 순서**: 7일 제한이 금칙어·중복보다 먼저라, 7일 안이면 무엇을 넣든 429다.

## 한계·다음 이슈

- 내 정보 응답에 「바꿀 수 있는 시각」(`nicknameChangeableAt`)을 넣을지는 프론트 화면을 만들 때 정한다 (노션 PRIV-02 「추가 검토」).
