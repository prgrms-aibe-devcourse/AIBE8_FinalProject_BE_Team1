# #79 키워드 원래 표기와 정리된 값 분리

- 이슈: #79, 담당: 태민, 작성일: 2026-12-08

## 한 줄 요약

`Keyword`의 `word`를 화면용 원래 표기(`displayWord`)와 비교용 정리된 값(`normalizedWord`)으로 나눴다.

## 한 일

| 종류    | 내용                                                                                           |
|---------|------------------------------------------------------------------------------------------------|
| 바뀐 것 | `Keyword` — `word`를 없애고 `displayWord`(앞뒤 공백만 지운 원래 표기), `normalizedWord`(공백 제거 소문자)를 둔다 |
| 바뀐 것 | `Keyword` — UNIQUE를 `uk_keyword_normalized_word`(`normalized_word` 컬럼)로 옮겼다             |
| 바뀐 것 | `KeywordService.seed()` — 기존 키워드를 `normalizedWord` 기준 Map으로 찾는다                   |
| 테스트  | `KeywordEntityTest` — `"  Test Word "`가 `displayWord` `"Test Word"`, `normalizedWord` `"testword"`로 저장됨 |
| 테스트  | `KeywordSeedTest` — 시드 키워드가 `오픈AI`, `SK하이닉스` 원래 표기를 가짐                     |

## 흐름

```
new Keyword("SK하이닉스", COLLECT, BIGTECH)
 → 카테고리가 ETC면 BusinessException (KEYWORD_CATEGORY_NOT_ALLOWED_EXCEPTION)
 → displayWord    = "SK하이닉스"   (strip: 앞뒤 공백만 제거)
 → normalizedWord = "sk하이닉스"   (normalize: 모든 공백 제거, 소문자)
 → 저장할 때 normalizedWord가 이미 있으면 UNIQUE 위반 (DataIntegrityViolationException)

화면(키워드 파일)은 displayWord를 보여 주고, 중복 검사, 태깅, 시드 조회는 normalizedWord를 쓴다.
```

## 핵심 메서드

### `Keyword` 생성자

- 하는 일: 받은 단어 하나로 원래 표기와 정리된 값을 함께 만든다.
- 왜 두 필드로 나눴는가: `word`에는 정리된 값만 있어서 화면에 `sk하이닉스`처럼 보였다. 원래 표기를 담을 칸이 필요했다.
- 왜 `word`를 남기지 않았는가: `word`는 그대로 두고 표시용 칸만 더하는 안(A)도 있었다. 하지만 `word`가 정리된 값을 뜻하면 읽는 사람이 원래 단어로 착각하기 쉽다. 그래서 이름으로 역할이 드러나게 `displayWord`, `normalizedWord`로 나눴다(B).
- 둘을 생성자에서 같이 만들어서 한쪽만 바뀌는 일이 없다. setter는 없다.

```java
this.displayWord = word.strip();
this.normalizedWord = normalize(word);
```

## 다른 사람이 쓰는 법

- dev를 받은 뒤 앱이나 테스트를 켜기 전에 로컬 DB에서 아래 SQL을 실행한다.

```sql
DROP TABLE IF EXISTS keyword_alias;
DROP TABLE IF EXISTS subscription;
DROP TABLE IF EXISTS keyword;
```

- 왜 지워야 하는가: 로컬 설정 `ddl-auto: update`는 없는 컬럼을 더하기만 하고, 컬럼 이름을 바꾸거나 지우지 못한다. 그래서 예전 `word` 컬럼(NOT NULL)이 남고, 새 코드는 그 칸을 채우지 않아 키워드 저장이 실패한다.
- 왜 지우는 게 제일 깔끔한가: 키워드 테이블에는 운영 데이터가 없고 시드 데이터뿐이다. 지우고 다시 켜면 새 구조로 테이블이 만들어지고 시드가 자동으로 다시 들어간다.
- 키워드 단어를 꺼낼 때: 화면에 보여 줄 값은 `getDisplayWord()`, 기사 제목과 비교하거나 같은 키워드인지 볼 값은 `getNormalizedWord()`.

## 헷갈리기 쉬운 것

- **`String.strip()`**: 앞뒤 공백을 지운다. `trim()`과 비슷하지만 유니코드 공백(전각 공백 등)까지 지운다. 이 저장소에서 처음 쓴다.
- **필드 이름과 컬럼 이름**: 스프링 부트 기본 설정이 카멜 표기를 스네이크 표기로 바꾼다. 그래서 `@UniqueConstraint`의 `columnNames`에는 필드 이름이 아니라 컬럼 이름 `normalized_word`를 쓴다.

## 한계, 다음 이슈

- 운영 DB는 `ddl-auto: validate`라 Hibernate가 스키마를 바꾸지 않는다. 배포 때 `word` 컬럼을 `display_word`, `normalized_word`로 바꾸는 컬럼 변경 SQL이 필요하다.
- 시드는 지금처럼 더하기만 한다. 이미 있는 키워드의 `displayWord`를 시드에서 고쳐도 DB에는 반영되지 않는다.
- 다음 이슈: 태깅과 카테고리 지정(COLLECT-03). 태깅은 `normalizedWord`와 별칭으로 비교한다.
