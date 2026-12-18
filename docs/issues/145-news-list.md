# #145 카테고리 기사 목록 API (커서 20개씩, 실시간 블록은 이투데이 먼저)

- 이슈: #145 · 담당: 태민 · 작성일: 2026-12-15

## 한 줄 요약

카테고리 파일 한 블록의 대표 기사를 20개씩 커서로 주는 `GET /api/public/news`를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/news?category=&block=&cursor=` — 카테고리 한 블록의 기사 20개와 다음 커서 |
| 새 클래스 | `NewsListService` — 커서를 풀고, 21개를 읽어 다음 페이지 여부와 다음 커서를 정함 |
| 새 클래스 | `NewsCursor` — "구간\|발행 시각\|id"를 URL 안전 Base64로 감싸고 푼다 |
| 새 클래스 | `NewsMapper` — 목록 한 줄을 `NewsResponse`로 바꾸고 요약을 150자로 자른다 |
| 새 클래스 | `NewsListRow` · `NewsResponse` — 쿼리 결과와 API 응답 |
| 바뀐 것 | `NewsArticleRepository` — `findNewsBlock()`, `findRealtimeBlock()` 추가 |
| 바뀐 것 | `NewsFeed.sectionOf()` — 이투데이는 구간 0, 그 밖은 구간 1 |
| 바뀐 것 | `ErrorCode` — `NEWS_INVALID_CURSOR_EXCEPTION` (400 "커서를 해석할 수 없습니다.") |
| 마이그레이션 | `V20261215_1030__add_news_article_list_index.sql` — `idx_news_article_list (block, is_representative, published_at)` |

## 흐름

```
GET /api/public/news?category=AI&block=REALTIME&cursor=...
  → category, block이 enum에 없음 → 400 INVALID_TYPE_EXCEPTION
  → NewsController.getNews()
  → NewsListService.getNews()
       ① NewsCursor.decode(cursor)
            비어 있으면 first() (구간 0, 9999-12-31, Long.MAX_VALUE)
            해석할 수 없으면 400 NEWS_INVALID_CURSOR_EXCEPTION
       ② 블록에 맞는 쿼리로 21개를 읽음
            NEWS     → findNewsBlock()      발행 시각 최신순, 같으면 id 큰 순
            REALTIME → findRealtimeBlock()  기준선 이후만, 이투데이 구간 먼저
       ③ 21개면 hasNext = true, 앞 20개만 응답
       ④ 마지막 기사의 구간, 발행 시각, id로 다음 커서를 만듦
       ⑤ NewsMapper.toResponse()로 응답 모양으로 바꿈 (요약 150자)
  → 200 CursorResponse<NewsResponse>
```

## 핵심 메서드

### `NewsArticleRepository.findRealtimeBlock()`

- 하는 일: 실시간 블록에서 이투데이를 끝까지 준 뒤 TechCrunch를 이어서 준다.
- 왜: 구간별로 차례로 조회하면 경계 페이지에서 쿼리가 두 번 나간다. 실시간 기사는 3일치뿐이라 한 쿼리에 구간 정렬 키를 붙였다. 느려지면 구간별 조회로 바꾸고, 커서는 화면이 열어 보지 않으니 API는 그대로다.
- 카테고리는 JOIN 대신 `EXISTS`로 거른다. 카테고리가 여러 개인 기사도 한 번만 나온다.

```java
AND na.publishedAt >= :baseline
AND ((CASE WHEN na.publisherDomain = :koreanDomain THEN 0 ELSE 1 END) > :section
    OR (... = :section AND na.publishedAt < :publishedAt)
    OR (... = :section AND na.publishedAt = :publishedAt AND na.articleId < :articleId))
ORDER BY (CASE ... END), na.publishedAt DESC, na.articleId DESC
```

### `NewsListService.getNews()`

- 하는 일: 21개를 읽어 21번째가 있으면 다음 페이지가 있다고 본다.
- 왜: COUNT 쿼리를 따로 보내지 않아도 된다. 첫 페이지는 "가장 먼 미래 시각, 가장 큰 id" 가짜 커서라서 커서 유무에 따라 쿼리를 나누지 않는다.

```java
boolean hasNext = rows.size() > PAGE_SIZE;
List<NewsListRow> page = hasNext ? rows.subList(0, PAGE_SIZE) : rows;
String nextCursor = hasNext ? nextCursor(block, page.getLast()) : null;
```

### `NewsCursor.decode()`

- 하는 일: 커서 문자열을 구간, 발행 시각, id로 푼다. 칸 수가 3이 아니거나, 숫자나 시각이 아니거나, Base64가 아니면 400을 던진다.
- 왜: 발행 시각을 자르지 않고 그대로 담아야 같은 초에 발행된 기사가 페이지 경계에서 빠지지 않는다.

```java
String[] parts = new String(Base64.getUrlDecoder().decode(value), UTF_8).split("\\|");
if (parts.length != 3) throw new BusinessException(ErrorCode.NEWS_INVALID_CURSOR_EXCEPTION);
return new NewsCursor(Integer.parseInt(parts[0]), LocalDateTime.parse(parts[1]), Long.parseLong(parts[2]));
```

### `NewsMapper.shortenSummary()`

- 하는 일: 요약이 150자를 넘으면 앞 149자에 "…"를 붙인다.
- 왜: 공통 수집 `SummaryCleaner.cut()`과 같은 규칙(코드 포인트로 세기, 149자, `stripTrailing()`, "…")에 맞췄다. 코드 포인트로 세서 이모지가 반으로 쪼개지지 않는다.

```java
int end = summary.offsetByCodePoints(0, SUMMARY_MAX_LENGTH - 1);
return summary.substring(0, end).stripTrailing() + "…";
```

## 헷갈리기 쉬운 것

- `SELECT new com.readme...NewsListRow(...)`: JPQL 생성자 프로젝션(조회 결과로 엔티티 대신 record를 바로 만드는 문법)이다. 다른 도메인 엔티티 `Article`은 쿼리 문자열 안에서만 쓰고 자바 코드로 들이지 않는다.
- 인덱스 끝에 `article_id`를 넣지 않았다. InnoDB 보조 인덱스 끝에는 PK가 붙어서, 발행 시각이 같을 때 id 순서도 인덱스로 읽힌다.

## 테스트로 잡은 버그

- `findRealtimeBlock()`이 `baseline`을 매개변수로 받기만 하고 WHERE에서 쓰지 않았다. 3일보다 오래된 실시간 기사도 나왔다.
- `NewsListServiceTest.실시간_블록에는_3일보다_오래된_기사가_나오지_않는다()`가 잡았고, `AND na.publishedAt >= :baseline`을 넣어 고쳤다.

## 한계·다음 이슈

- 실시간 기준선은 아직 "지금으로부터 3일 전"이다. 명세의 기준선(마지막 NewsData.io 수집 성공 시각 - 12시간)은 현정님 마지막 성공 시각 메서드가 오면 `NewsListService.realtimeBaseline()`을 바꾼다. 그 전까지는 두 블록이 같은 시간대를 겹쳐 보여 줄 수 있다.
- 첫 페이지 Redis 캐시(NEWS-P04, P05)는 이 이슈 범위 밖이다.
- 실시간 블록 정렬은 인덱스를 못 쓴다. 부하 테스트에서 느리면 구간별 조회로 바꾼다.
- 없는 category나 block은 공통 `INVALID_TYPE_EXCEPTION`으로 나간다. 명세의 "잘못된 카테고리", "잘못된 블록"처럼 나뉘지 않는다.
- 필수 파라미터를 빼면 `MissingServletRequestParameterException`을 받는 핸들러가 없어 500으로 갈 것으로 보인다 (코드로만 확인, 요청으로는 확인하지 않음). `GlobalExceptionHandler`는 팀장 담당이라 고치지 않았다.
