# #204 출처와 발행 시각으로 오래된 글 삭제

- 이슈: #204 · 담당: 현정 · 작성일: 2026-12-19

## 한 줄 요약

출처 하나에서 기준 시각보다 먼저 발행된 글을 `article`에서 한 번에 지우고 지운 수를 돌려준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| ArticleRepository | `deleteAllBySourceIdPublishedBefore()`로 조건에 맞는 글을 DELETE 한 번으로 지운다. |
| ArticleService | `deleteArticlesPublishedBefore()`로 입력을 검사하고 지운 수를 돌려준다. |
| 테스트 | `ArticlePublishedBeforeDeleteQueryTest` · `ArticlePublishedBeforeDeleteInputTest` |

## 흐름

```text
ArticleService.deleteArticlesPublishedBefore(sourceId, publishedBefore)
  ├─ sourceId나 publishedBefore가 null → INVALID_INPUT_EXCEPTION (저장소 호출 없음)
  └─ 둘 다 있음 → ArticleRepository.deleteAllBySourceIdPublishedBefore(sourceId, publishedBefore)
                   ├─ 성공 → 지운 행 수 반환 (지울 글이 없거나 없는 출처면 0)
                   └─ DB 오류 → 호출한 쪽에 그대로 전파
```

## 핵심 결정

### null이면 예외를 던진다

null로 쿼리를 실행하면 `source_id = null`이나 `published_at < null` 조건이 아무 글도 고르지 않아서 0이 돌아온다.
그러면 지울 글이 없는 경우와 부르는 코드가 잘못된 경우가 같은 0으로 보인다.
#203 `findSourceIdByName()`도 빈 이름에 같은 예외를 던진다.

### DELETE 한 번으로 지운다

글을 먼저 조회하지 않고 `@Modifying` JPQL DELETE 한 번으로 지운다.
`article`은 수천에서 만 개 수준이라 나눠 지우지 않아도 잠금 시간이 짧다.

### 메서드 이름에 비교 조건을 적는다

이 메서드는 오래됐는지를 스스로 판단하지 않고 받은 시각과 `published_at`을 비교만 한다.
7일 같은 기준은 부르는 쪽이 정한다.
저장소 이름은 Spring Data 메서드 이름 규칙(`deleteBySourceIdAndPublishedAtBefore`)과 다르게 써서 글마다 조회하고 지우는 메서드로 오해하지 않게 한다.

## 다른 사람이 쓰는 법

`ArticleService`를 주입하고 `deleteArticlesPublishedBefore(sourceId, publishedBefore)`를 호출한다.

- `sourceId`: `SourceService.findSourceIdByName()`(#203)으로 찾은 출처 id
- `publishedBefore`: 이 시각보다 먼저 발행된 글을 지운다. GeekNews 7일 정리는 `LocalDateTime.now().minusDays(7)`을 넘긴다.

기준 시각과 같은 시각에 발행된 글은 지우지 않는다.
`article`만 지우므로 다른 테이블이 이 글을 참조하면 그 행은 부르는 쪽이 먼저 지운다.

## 헷갈리기 쉬운 것

- 파생 쿼리 `deleteBy...`는 조건에 맞는 글을 SELECT로 읽은 뒤 글마다 DELETE를 실행한다. 이 메서드는 `@Query`로 쓴 DELETE라서 SELECT 없이 한 번만 실행한다.
- 이 DELETE는 영속성 컨텍스트(트랜잭션 동안 조회한 엔티티를 보관하는 곳)를 거치지 않는다. 같은 트랜잭션에서 이미 조회한 글은 지운 뒤에도 `findById()`로 조회될 수 있다.

## 한계·다음 이슈

- `(source_id, published_at)` 인덱스가 없어서 DELETE가 `article` 전체를 훑는다. 인덱스는 #115에서 다룬다.
- 7일 지난 GeekNews 글을 지우는 스케줄러는 테크 피드 담당(지웅)이 만든다.
- 지운 글이 RSS 피드에 남아 있으면 다음 수집 때 다시 저장될 수 있다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 671개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 그 출처의 기준 전 글만 삭제 | 테스트 | 대상 출처의 1일 전 · 1초 전 글 2개를 지우고 2를 돌려줌 |
| 기준 시각과 같은 글 · 기준 뒤 글 · 다른 출처 글 | 테스트 | 모두 남음 |
| `sourceId` null · `publishedBefore` null | 테스트 | `INVALID_INPUT_EXCEPTION` · 저장소를 부르지 않음 |
| 실행되는 SQL | 테스트 실행 중 SQL 로그 | SELECT 없이 `delete ... where source_id=? and published_at<?` 한 번 |
