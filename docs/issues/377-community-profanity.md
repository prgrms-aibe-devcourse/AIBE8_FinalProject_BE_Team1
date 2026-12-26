# #377 자유게시판 욕설 검사

- 이슈: #377 · 담당: 영서 · 작성일: 2026-12-26

## 한 줄 요약

글·댓글에 욕설이 있는지 알려 주는 `ProfanityChecker`를 만들었다. 등록을 거절하는 일은 글(#378)·댓글(#379)에서 이 검사기를 불러서 한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `ProfanityChecker` — 문장에 욕설이 있으면 `true` |
| 새 파일 | `src/main/resources/profanity-patterns.txt` — 욕설 정규식 |
| 테스트 | `ProfanityCheckerTest` — 막힐 문장과 통과할 문장 |

## 흐름

```
"씨1발 뭐야"
 → ① 소문자로 바꾸고, 글자 사이의 숫자·특수문자를 지운다   → "씨발 뭐야"
 → ② 규칙을 하나씩 대 본다                                → 시발 계열과 일치 → true
```

## 핵심 메서드

### `ProfanityChecker.containsProfanity()`

- 하는 일: 규칙 중 하나라도 맞으면 `true`
- 왜 닉네임 검사기를 쓰지 않나: `BannedNicknameChecker`는 공백까지 지우고 검사한다. 평범한 문장 25개를 넣어 보니 "다시 발표", "새 신발", "보지 마세요"를 포함해 25개를 모두 막았다. 닉네임은 다른 것을 쓰면 되지만 글은 그럴 수 없다

```java
String letters = INSERTED_SYMBOLS.matcher(text.toLowerCase()).replaceAll("");
return profanityPatterns.stream()
        .anyMatch(pattern -> pattern.matcher(letters).find());
```

## 다른 사람이 쓰는 법

- 규칙 추가: `profanity-patterns.txt`에 정규식 한 줄. 서버를 다시 켜면 반영된다
- 규칙을 바꾸면 `ProfanityCheckerTest`에 막힐 문장과 통과할 문장을 같이 넣는다

## 헷갈리기 쉬운 것

- `(?!점)`: 바로 뒤가 "점"이면 맞지 않은 것으로 본다. `시발(?!점)`은 "시발"은 찾고 "시발점"은 지나간다
- `(?<!다)`: 바로 앞이 "다"면 맞지 않은 것으로 본다. "다시발송"이 통과한다

## 한계·다음 이슈

- "시 발"처럼 띄어 쓴 욕은 찾지 못한다. 띄어쓰기를 지우면 "다시 발표"도 막힌다. 신고로 처리한다
- "1시발"처럼 "시" 바로 앞에 숫자를 붙이면 통과한다. "7시발 열차"와 구분하지 못한다
- 목록에 없는 새 욕은 계속 보충해야 한다
