# #205 한 출처의 글을 최신순으로 커서 조회

- 이슈: #205 · 담당: 현정 · 작성일: 2026-12-19

## 한 줄 요약

출처 하나의 글을 발행 시각 최신순으로 size개씩 읽고 `CursorResponse<ArticleContent>`로 돌려준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| ArticleRepository | `findLatest()`로 출처 하나의 글을 최신순으로 읽는다. |
| ArticleCursor | 새 record다. 커서 문자열을 `decode()`로 풀고 `encode()`로 만든다. |
| ArticleService | `findLatestArticles()`로 한 페이지를 읽고 다음 커서를 만든다. |
| ErrorCode | `ARTICLE_INVALID_CURSOR_EXCEPTION`(400)을 추가했다. |
| 테스트 | `ArticleLatestQueryTest` · `ArticleLatestSizeTest` · `ArticleLatestCursorTest` |

## 흐름

```text
ArticleService.findLatestArticles(sourceId, baseline, cursor, size)
  ├─ size가 0 이하이거나 100보다 큼 → INVALID_INPUT_EXCEPTION(400)
  ├─ ArticleCursor.decode(cursor)
  │    ├─ null이거나 공백뿐 → 첫 페이지 (두 값 모두 null)
  │    ├─ 풀 수 없음 → ARTICLE_INVALID_CURSOR_EXCEPTION(400)
  │    └─ 풀림 → 앞 페이지 마지막 글의 publishedAt과 id
  ├─ ArticleRepository.findLatest(..., Limit.of(size + 1))
  ├─ ArticleMapper.toContentList(articles)
  └─ size + 1개째가 있으면 hasNext = true
       → 마지막 글로 nextCursor를 만들고 CursorResponse로 돌려준다
```

## 핵심 결정

### 커서를 문자열 하나로 받는다

커서 문자열은 `발행 시각|id`를 URL-safe Base64로 바꾼 값이다.
GeekNews 목록과 기술 블로그 목록은 정렬 순서가 같아서 커서 내용도 같다.
커서를 풀고 만드는 코드와 `hasNext` 판단을 `findLatestArticles` 한 곳에 둔다.
부르는 쪽은 커서 문자열을 넘기고 `items`를 자기 응답 DTO로 바꾸기만 한다.

### 첫 페이지도 같은 쿼리로 읽는다

커서가 없으면 `publishedAt`과 `id`에 null을 넘긴다.
JPQL의 `:publishedAt is null` 조건이 참이 되어 커서 조건만 건너뛴다.
첫 페이지용 쿼리를 따로 두지 않아서 출처와 정렬 조건을 한 곳에서 고친다.

### 기준 시각은 비울 수 있다

`baseline`이 null이면 기준 시각 조건을 건너뛴다.
기술 블로그 글은 지우지 않으므로 기술 블로그 목록은 null을 넘겨서 모든 글을 읽는다.
GeekNews 목록은 7일 전 시각을 넘긴다.

### size와 커서가 틀리면 예외를 던진다

틀린 size를 빈 목록으로 덮으면 부르는 코드의 실수가 드러나지 않는다.
size는 1부터 100까지 받는다.
틀린 커서는 원인을 알 수 있도록 커서 전용 에러 코드로 막는다.

## 다른 사람이 쓰는 법

`ArticleService`를 주입하고 `findLatestArticles(sourceId, baseline, cursor, size)`를 호출한다.

- `sourceId`: `SourceService.findSourceIdByName()`(#203)으로 찾은 출처 id
- `baseline`: GeekNews는 7일 전 시각 · 기술 블로그는 null
- `cursor`: 첫 페이지는 null · 다음 페이지는 앞 응답의 `nextCursor`
- `size`: 1부터 100까지 · 목록은 20을 쓴다

## 헷갈리기 쉬운 것

- 다음 페이지 조건은 "발행 시각이 이르거나 발행 시각이 같고 id가 작은 글"이다. 발행 시각이 같은 글이 페이지 경계에 걸려도 겹치거나 빠지지 않는다.
- `Limit.of(size + 1)`로 한 개 더 읽는다. 더 읽은 글이 있으면 다음 페이지가 있다는 뜻이고 응답에는 넣지 않는다.
- `NEWS_INVALID_CURSOR_EXCEPTION`과 메시지가 같지만 응답의 `code` 칸은 상수 이름이라서 서로 다르다.

## 한계·다음 이슈

- 테크 피드의 GeekNews 목록과 기술 블로그 목록 API는 각 담당이 이 메서드를 불러 만든다.
- 운영 데이터로 쿼리 실행 계획을 확인하지 않았다. 조회가 느려지면 첫 페이지와 다음 페이지 쿼리를 나눌지 다시 본다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 668개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 최신순 정렬과 같은 시각의 id 순서 | 테스트 | 발행 시각 내림차순 · id 내림차순 |
| 이어 부르기 | 테스트 | 글 5개를 size 2로 세 번 읽어 겹침과 빠짐이 없음 |
| 같은 시각 글의 페이지 경계 | 테스트 | 겹침과 빠짐이 없음 |
| 기준 시각 | 테스트 | 첫 페이지와 다음 페이지 모두 이른 글이 빠짐 |
| 빈 커서와 공백 커서 | 테스트 | 첫 페이지 |
| 틀린 커서 4가지 | 테스트 | `ARTICLE_INVALID_CURSOR_EXCEPTION` · 저장소를 부르지 않음 |
| size 0 · -1 · 101 · `Integer.MAX_VALUE` | 테스트 | `INVALID_INPUT_EXCEPTION` · 저장소를 부르지 않음 |
| 로컬 DB GeekNews 40개 | `findLatestArticles(910, null, null, 20)` 뒤 `nextCursor`로 다시 호출 | 1페이지 20개(`hasNext` true) · 2페이지 20개(`hasNext` false) · 40개 모두 다르고 SQL 최신순 결과와 같음 |
