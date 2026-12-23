# #329 GeekNews 글 목록 API

- 이슈: #329 · 담당: 지웅 · 작성일: 2026-12-23

## 한 줄 요약

로그인 없이 최근 7일 GeekNews 글을 최신순으로 20개씩 보는 API가 생겼다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/tech-feeds/geeknews/articles?cursor=` — 최근 7일 GeekNews 글, 최신순 20개씩 (FEED-02) |
| 새 클래스 | `GeekNewsService` — 출처를 찾고 collect에 글 목록을 맡긴다 |
| 새 클래스 | `GeekNewsArticleResponse` — `{ id, title, content, link, source, date }`. 프론트 `NewsArticle`과 같은 모양 |
| 바뀐 것 | `GeekNewsMapper` — 목록 변환 `toResponse` 추가 (content는 요약, source는 "GeekNews") |

collect · global 코드는 고치지 않았다.

## 흐름

```
GET /api/public/tech-feeds/geeknews/articles?cursor=   (토큰 없이)
  → GeekNewsController.getArticles()
  → GeekNewsService.getArticles(cursor)
       ① SourceService.findSourceIdByName("GeekNews") — 없으면 빈 목록
       ② baseline = 서울 시각 기준 지금 - 7일
       ③ ArticleService.findLatestArticles(sourceId, baseline, cursor, 20)
            틀린 커서면 400 (ARTICLE_INVALID_CURSOR_EXCEPTION)
       ④ GeekNewsMapper.toResponse()로 바꾼다
  → CursorResponse(items, nextCursor, hasNext)
```

## 핵심 메서드

### `GeekNewsService.getArticles()`

- 하는 일: GeekNews 출처 id를 찾고, 7일 기준으로 collect의 커서 목록을 받아 응답 모양으로 바꾼다.
- 왜 이름으로 찾나: GeekNews 출처에는 slug가 없다. 켜짐 여부를 따지지 않는 `findSourceIdByName`을 써서, 관리자가 출처를 꺼도(#310) 이미 모은 7일치 글은 보여 준다. 이름은 `TechFeedSource.GEEKNEWS.getLabel()`과 같은 "GeekNews"다.
- 왜 7일 기준을 또 거나: 7일 정리(#280)는 하루 한 번(04:00)이라, 정리 전에는 7일이 지난 글이 남아 있을 수 있다.
- 글 목록은 기술 블로그 목록(`TechBlogService`)과 같은 collect 메서드를 쓴다. 커서 · hasNext 계산도 그 메서드가 한다.

```java
Optional<Long> sourceId = sourceService.findSourceIdByName(TechFeedSource.GEEKNEWS.getLabel());
if (sourceId.isEmpty()) return CursorResponse.empty();
LocalDateTime baseline = LocalDateTime.now(SEOUL).minus(RETENTION);
CursorResponse<ArticleContent> page = articleService.findLatestArticles(sourceId.get(), baseline, cursor, PAGE_SIZE);
```

## 헷갈리기 쉬운 것

- 틀린 커서의 에러 코드는 collect의 `ARTICLE_INVALID_CURSOR_EXCEPTION`이다. 구독 목록의 `TECH_FEED_INVALID_CURSOR_EXCEPTION`과 이름이 다르지만 둘 다 400이고 메시지가 같다.

## 한계·다음 이슈

- 출처 이름이 "GeekNews"에서 바뀌면 목록이 빈다. 막으려면 GeekNews 출처에 slug를 넣어야 하는데, collect의 Source를 바꾸는 일이라 하지 않았다.
- 실제 로컬 DB에는 7일이 지난 GeekNews 글이 없어서, 7일 경계는 테스트로만 확인했다.
- #115(article 복합 인덱스), #116(테크 피드 목록 Redis 캐시)의 대상 API가 이것이다.
