# #64 ErrorCode는 팀원이 자기 구역에 추가할 수 있다고 규칙에 적기

- 이슈: #64 · 담당: 영서 · 작성일: 2026-12-07

## 한 줄 요약

"global은 팀장만 수정"이 적힌 곳마다 "ErrorCode만 각자 자기 구역에 추가한다"는 예외를 함께 적었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 문서 | `CLAUDE.md` 「구조」 — global 줄 아래에 "단, ErrorCode는 각자 자기 도메인 구역에 추가한다" |
| 바뀐 것 | `global/exception/package-info.java` — 팀장만 수정 목록에서 ErrorCode를 빼고 예외를 적음 |
| 문서 | `CONVENTION.md` 「패키지 구조」, `README.md` 패키지 목록 — global 줄에 같은 예외 |

## 왜 고쳤나

- 팀원이 AI(Claude Code)로 ErrorCode를 추가하려 하면 거절당했다.
- Claude는 CLAUDE.md를 꼭 따라야 하는 지시로 읽는다. CLAUDE.md에는 "global/ — 팀장만 수정"만 있고, `ErrorCode.java`가 `global/exception/` 안에 있어서 팀장만 고치는 파일로 판단했다. `package-info.java`도 "ErrorCode — 팀장만 수정"이었다.
- 원래 의도는 `ErrorCode.java` 주석과 CONVENTION.md 「Backend 규칙」대로 "각자 자기 도메인 구역에 추가"다. 구역을 나눠 둔 것도 각자 추가할 때 Git 충돌을 피하려는 것이다.

## 다른 사람이 쓰는 법

```java
// 1. ErrorCode.java 자기 구역에 한 줄 추가
KEYWORD_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "키워드를 찾을 수 없습니다."),

// 2. 자기 Service에서 던진다. 응답은 GlobalExceptionHandler가 알아서 만든다
throw new BusinessException(ErrorCode.KEYWORD_NOT_FOUND_EXCEPTION);
```

- `GlobalExceptionHandler`, `BusinessException`은 고치지 않는다. 새 ErrorCode가 생겨도 고칠 필요가 없다.

## 한계·다음 이슈

- 동작이 바뀌는 코드는 없다 (`package-info.java`는 주석만 바뀜).
