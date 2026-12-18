# #143 RSS와 NewsData.io가 재사용할 공통 article 저장 단계 분리

- 이슈: #143 · 담당: 현정 · 작성일: 2026-12-14

## 한 줄 요약

RssCollector에 있던 article 저장 코드를 ArticleService로 옮겨서 RSS와 NewsData.io가 같은 저장 단계를 쓰게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 것 | `ArticleSaveRequest` · 저장할 글 여섯 칸과 저장 조건 |
| 새 것 | `ArticleMapper` · MapStruct로 요청을 `Article`로 바꿈 |
| 새 것 | `ArticleService` · 저장 · GUID 일괄 조회 · GUID 중복 판별 |
| 새 것 | `CodePointSize` · 글자 수를 코드 포인트로 세는 검증 |
| 바뀐 것 | `ArticleRepository` · `existsBySourceIdAndGuid()` 추가 |
| 바뀐 것 | `RssCollector` · `ArticleService`로 저장하고 길이 검사 코드를 지움 |
| 테스트 | `ArticleServiceTest` 18개 추가 |
| 테스트 | `CollectServiceTest` 2개 추가 · 1개 수정 |

## 흐름

```
RssCollector.collect()
  ① 피드를 읽음
  ② articleService.findSavedGuids()로 저장된 GUID를 한 번에 받음
       목록이 비어 있으면 DB를 조회하지 않음
  ③ 글마다
       저장된 GUID면 duplicate
       요약을 정리하고 ArticleSaveRequest를 만듦
       articleService.saveNew()
         검증에 걸리면 INVALID_INPUT_EXCEPTION → skipped
         uk_article_source_guid 위반이면 → duplicate
         다른 예외면 → 다시 던짐 (CollectService가 FAILED를 남김)
         성공하면 → 글 id를 newArticleIds에 넣고 saved
```

## 핵심 메서드

### `ArticleService.save()`

- 하는 일: 같은 출처에 같은 GUID가 있으면 빈 값을 돌려주고 없으면 `saveNew()`로 저장해서 id를 돌려준다.
- 누가 쓰나: 글을 한 건씩 저장하는 쪽이 쓴다. NewsData.io 수집기 연결은 이 이슈 범위 밖이다.

### `ArticleService.saveNew()`

- 하는 일: 저장 조건을 검사하고 저장해서 id를 돌려준다. 중복 조회는 하지 않는다.
- 누가 쓰나: GUID를 미리 한 번에 조회한 RssCollector가 쓴다.
- 왜 DB 예외를 잡지 않나: REQUIRED 트랜잭션 안에서 예외를 삼키면 바깥 트랜잭션이 커밋할 때 `UnexpectedRollbackException`이 난다. 그래서 트랜잭션이 끝난 바깥에서 판별한다.

```java
if (!validator.validate(request).isEmpty()) {
    throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION);
}
return articleRepository.save(articleMapper.toEntity(request)).getId();
```

### `ArticleService.isGuidDuplicate()`

- 하는 일: `DataIntegrityViolationException`이 `uk_article_source_guid` 위반이면 true를 돌려준다.
- 왜: 바깥 예외가 같아도 null 칸 같은 다른 DB 오류는 중복으로 세면 안 된다.

```java
return e.getCause() instanceof ConstraintViolationException cause
        && cause.getConstraintName() != null
        && cause.getConstraintName().endsWith(GUID_UNIQUE_KEY);
```

## 저장 조건

| 칸 | 조건 |
| --- | --- |
| `sourceId` · `publishedAt` | null이 아님 |
| `guid` · `title` | 비어 있지 않음 · 500자 이하 |
| `summary` · `link` | 비어 있지 않음 · 1,000자 이하 |

- 글자 수는 코드 포인트로 센다. 이모지 하나를 1자로 센다.
- 조건을 어기면 `INVALID_INPUT_EXCEPTION`을 던진다.

## 다른 사람이 쓰는 법

- 글을 한 건씩 저장하면 `articleService.save(request)`를 쓴다.
  - 새 글이면 `Optional.of(id)`를 받고 이미 있으면 `Optional.empty()`를 받는다.
- 발행 시각이 없는 글은 부르는 쪽에서 시각을 채워 넘긴다.
- 요약 정리 같은 값 다듬기도 부르는 쪽에서 끝낸 뒤 넘긴다.
- 저장 조건을 어기면 `BusinessException(INVALID_INPUT_EXCEPTION)`이 난다. 이 기사만 실패로 셀지는 부르는 쪽이 정한다.
- 바깥에 `@Transactional`이 있으면 그 트랜잭션에 참여한다. 바깥이 롤백되면 article도 롤백된다.
- 조회 뒤 다른 수집이 같은 글을 먼저 저장하면 `DataIntegrityViolationException`이 난다. 트랜잭션 밖에서 잡아 `isGuidDuplicate()`로 판별한다.

## 헷갈리기 쉬운 것

**`ArticleSaveRequest`가 record이고 `dto` 바로 아래에 있는 이유**
- HTTP 요청 본문이 아니라 수집기가 서비스에 넘기는 값이다.
- setter로 값을 다듬을 일이 없어서 record로 썼다.
- CONVENTION에서 요청·응답이 아닌 값은 `dto` 바로 아래에 둔다.

**`@Size` 대신 `@CodePointSize`를 쓰는 이유**
- `@Size`는 `String.length()`로 세서 이모지 하나를 2자로 센다.
- MySQL `varchar(500)`는 이모지 하나를 1자로 센다.

**제약 이름에 `endsWith()`를 쓰는 이유**
- MySQL은 제약 이름 앞에 테이블 이름을 붙여 `article.uk_article_source_guid`로 준다.

## 확인 결과

- `./gradlew spotlessCheck test`가 통과했다. (테스트 369개)
- `ArticleServiceTest`
  - 새 글이면 여섯 칸이 요청 값 그대로 저장되고 id가 나온다.
  - 같은 출처에 같은 GUID가 있으면 빈 값이 나온다.
  - 필수값이 없거나 길이를 넘으면 저장하지 않고 입력값 예외가 난다.
  - 이모지 500개 제목이 저장된다.
  - 바깥 트랜잭션이 롤백되면 글도 없다.
  - 저장된 GUID만 골라서 돌려주고 빈 목록이면 빈 집합을 돌려준다.
  - 같은 글을 다시 저장한 예외는 GUID 중복이고 null 칸 예외는 아니다.
- `CollectServiceTest`
  - 기존 저장 · 중복 · 동시 중복 · 중간 실패 · 이벤트 테스트가 그대로 통과한다.
  - 저장 조건을 어긴 글은 제외로 센다.
  - 중복이 아닌 DB 제약 오류는 FAILED를 남긴다.

## 한계·다음 이슈

- NewsData.io 수집기에서 `save()`를 부르는 연결은 이 이슈 범위 밖이다.
- 빈 요약 글도 `saveNew()`를 한 번 불러서 검증에서 거른다.
- `isGuidDuplicate()`는 DB를 쓰지 않지만 클래스의 읽기 전용 트랜잭션이 열린다.
