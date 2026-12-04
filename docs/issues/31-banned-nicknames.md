# #31 닉네임 금칙어 막기

- 이슈: #31 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

욕설·운영자 사칭 단어가 들어간 닉네임으로 가입하면 400 `BANNED_NICKNAME_EXCEPTION`, 중복 확인은 `available: false`.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 파일 | `src/main/resources/banned-nicknames.txt` — 금칙어 목록 (한 줄에 하나, `#`은 설명) |
| 새 클래스 | `BannedNicknameChecker` — 닉네임에 금칙어가 들어 있는지 검사 |
| 바뀐 것 | `MemberService` — 가입(`validateNewNickname`)·중복 확인(`checkNickname`)에서 검사 |
| 에러 | `BANNED_NICKNAME_EXCEPTION` (400) |

## 흐름

```
서버 시작 → BannedNicknameChecker가 banned-nicknames.txt를 읽어 공백 제거·소문자로 저장

POST /api/public/auth/signup {nickname: "Ad Min01"}
 → MemberService.createMember() → validateNewNickname()
      ① 금칙어 포함?  "admin01"에 "admin"이 있음 → 400 BANNED_NICKNAME_EXCEPTION
      ② 중복?        → 409 DUPLICATE_NICKNAME_EXCEPTION
```

## 핵심 메서드

### `BannedNicknameChecker.containsBannedWord()`

- 하는 일: 닉네임의 공백을 지우고 소문자로 바꾼 뒤, 금칙어 중 하나라도 들어 있으면 true.
- 왜 "포함"으로 검사하나: "나는관리자다"처럼 앞뒤에 글자를 붙여 피하지 못하게.
- 왜 공백을 지우나: "관리 자", "Ad Min"처럼 띄어 써서 피하지 못하게.

```java
public boolean containsBannedWord(String nickname) {
    String normalized = normalize(nickname);   // 공백 제거 + 소문자
    return bannedWords.stream().anyMatch(normalized::contains);
}
```

### 목록을 resources 파일에 둔 이유

- 단어를 추가할 때 Java 코드를 고치지 않고 파일에 한 줄만 넣으면 된다. 서버를 다시 켜면 반영된다.
- DB에 두면 관리자 화면에서 고칠 수 있지만 테이블·API가 더 필요해서, 지금은 파일로 충분하다.

## 다른 사람이 쓰는 법

- 금칙어 추가: `banned-nicknames.txt`에 한 줄 추가 (PR로)
- 닉네임을 받는 다른 기능도 `bannedNicknameChecker.containsBannedWord()`를 쓴다 (닉네임 변경 이슈에서 재사용)

## 헷갈리기 쉬운 것

- **포함 검사의 부작용**: 정상 단어 안에 금칙어가 들어 있으면 같이 막힌다 (예: "새끼"가 들어간 다른 단어). 문제가 생기면 그 단어를 목록에서 빼거나 더 긴 단어로 바꾼다.

## 한계·다음 이슈

- 채팅·커뮤니티 글의 금칙어는 이 클래스가 아니라 그 기능에서 따로 정한다 (닉네임 전용 목록).
