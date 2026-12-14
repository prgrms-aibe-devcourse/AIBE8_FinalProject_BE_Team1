# #157 ArticleService save()와 saveNew() 이름 바꾸기

- 이슈: #157 · 담당: 현정 · 작성일: 2026-12-14

## 한 줄 요약

`ArticleService`의 두 저장 메서드 이름을 동작이 드러나는 이름으로 바꿨다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| ArticleService | `save()`를 `saveIfAbsent()`로 바꿨다. |
| ArticleService | `saveNew()`를 `saveWithoutDuplicateCheck()`로 바꿨다. |
| RssCollector | 호출 코드를 새 이름으로 바꿨다. |
| ArticleServiceTest | 호출 코드를 새 이름으로 바꿨다. |

두 메서드의 동작과 반환값은 바꾸지 않았다.

## 이름을 정한 이유

- `save()`는 태민님만 쓰는 메서드라서 태민님 요청을 반영해 `saveIfAbsent()`로 바꿨다.
- `saveIfAbsent()`는 중복이 없으면 저장한다는 뜻이다.
- `saveNew()`는 저장 제약 검사는 하고 중복 검사만 하지 않는다.
- 그래서 중복 검사 없이 저장한다는 뜻을 담아 `saveWithoutDuplicateCheck()`로 바꿨다.

## 다른 사람이 쓰는 법

| 메서드 | 같은 출처·guid가 있을 때 | 반환값 |
| --- | --- | --- |
| `saveIfAbsent()` | 저장하지 않는다 | `Optional.empty()` |
| `saveWithoutDuplicateCheck()` | DB가 `DataIntegrityViolationException`을 던진다 | 저장한 글 ID |

두 메서드 모두 저장 제약을 어기면 `INVALID_INPUT_EXCEPTION`을 던진다.

## 확인 결과

- `./gradlew spotlessCheck test`가 통과했다. 전체 테스트 402개 중 실패는 0개였다.
- `ArticleServiceTest` 20개가 새 이름으로 통과했다.
