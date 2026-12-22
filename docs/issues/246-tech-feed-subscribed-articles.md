# #246 테크 피드 구독한 글 모아 보기 API

- 이슈: #246 · 담당: 지웅 · 작성일: 2026-12-21

## 한 줄 요약

구독한 키워드마다 글 블록(전체 수 + 최신 5개)을 주는 API와, 키워드 하나의 글 전체를 커서로 20개씩 주는 API를 만들었다. 지금은 Hacker News 글만 담는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/tech-feeds/subscriptions/blocks` — 구독한 키워드마다 `{ keywordId, word, totalCount, articles: 최신 5개 }`. 내 구독 목록 순서, 구독이 없으면 `[]` |
| API | `GET /api/tech-feeds/subscriptions/{keywordId}/articles?cursor=` — 그 키워드가 붙은 글 전체, 최신순 20개씩 `CursorResponse` |
| 새 응답 | `TechFeedArticleResponse(source, id, title, content, link, discussionLink, date)` — HN · GeekNews 글을 같은 모양으로 담는다. 프론트 `TechFeedSubscribedArticle`과 같다 |
| 새 응답 | `TechFeedSubscribedBlockResponse(keywordId, word, totalCount, articles)` |
| 새 enum | `TechFeedSource`(HACKER_NEWS "Hacker News", GEEKNEWS "GeekNews") — 응답에는 label을 준다 |
| 새 커서 | `HnItemCursor(postedAt, id)` — `postedAt|id`를 URL용 Base64로 |
| 새 쿼리 | `HnItemRepository.findKeywordItems(keywordId, postedAt, id, limit)`, `HnItemTagRepository.countByKeywordId(keywordId)` |
| ErrorCode | `TECH_FEED_INVALID_CURSOR_EXCEPTION`(400), `TECH_FEED_SUBSCRIPTION_NOT_FOUND_EXCEPTION`(404) — 지웅 구역 |

## 흐름

```
GET /blocks → TechFeedSubscriptionController.getSubscribedBlocks()
     → TechFeedSubscriptionService.getSubscribedBlocks(memberId)
          ① findSubscribedKeywords(): 구독을 구독한 순서로 읽고 키워드 파일에서 단어를 붙인다 (파일에서 빠진 키워드는 건너뛴다)
          ② 키워드마다 countByKeywordId()로 전체 수, findKeywordItems(첫 커서, 5개)로 최신 글
     → 200 [ { keywordId, word, totalCount, articles }, ... ]  (구독이 없으면 [])

GET /{keywordId}/articles?cursor= → getKeywordArticles(memberId, keywordId, cursor)
          ① HnItemCursor.decode(cursor): 없으면 첫 페이지, 해석 못 하면 400 TECH_FEED_INVALID_CURSOR_EXCEPTION
          ② 구독하지 않은 키워드면 404 TECH_FEED_SUBSCRIPTION_NOT_FOUND_EXCEPTION
          ③ findKeywordItems(..., Limit.of(21)): 21개면 다음 페이지가 있다
          ④ 앞 20개만 주고, 마지막 글로 다음 커서를 만든다
     → 200 { items, nextCursor, hasNext }
(두 API 모두 로그인하지 않았으면 401)
```

## 핵심 메서드

### `HnItemRepository.findKeywordItems()`

- 하는 일: 키워드 하나가 붙은 HN 글을 커서 뒤부터 최신순으로 읽는다. 블록(첫 커서, 5개)과 목록(커서, 21개)이 같이 쓴다.
- 왜: 태그는 `(keyword_id, hn_item_id)`가 유니크라 키워드 하나로 join해도 글이 한 번만 나온다. 정렬(작성 시각 desc, id desc)과 커서 조건을 짝지어 작성 시각이 같은 글이 페이지 경계에 걸쳐도 빠지거나 겹치지 않는다.

```java
select h from HnItem h join HnItemTag t on t.hnItem = h
where t.keywordId = :keywordId
and (h.postedAt < :postedAt or (h.postedAt = :postedAt and h.id < :id))
order by h.postedAt desc, h.id desc
```

### `TechFeedSubscriptionService.getKeywordArticles()`

- 하는 일: 위 ①~④ 순서로 한 페이지를 만든다.
- 왜: 커서를 먼저 풀어서, 구독 여부와 상관없이 틀린 커서는 400이다. 구독하지 않은 키워드는 프론트 실수를 드러내려고 빈 목록이 아니라 404로 막는다.

```java
HnItemCursor current = HnItemCursor.decode(cursor);
if (!techFeedSubscriptionRepository.existsByMemberIdAndKeywordId(memberId, keywordId)) {
    throw new BusinessException(ErrorCode.TECH_FEED_SUBSCRIPTION_NOT_FOUND_EXCEPTION);
}
```

### `TechFeedSubscriptionService.getSubscribedBlocks()`

- 하는 일: 구독한 키워드마다 전체 수와 최신 5개를 담는다.
- 왜: 프론트는 블록에 보이는 글보다 전체 수가 많으면 "더 보기" 줄에 남은 수를 보여 준다. 태그가 `(keyword_id, hn_item_id)` 유니크라 태그 수가 곧 글 수다. 구독은 최대 10개라 쿼리는 많아야 1 + 10 × 2번이다.

## 헷갈리기 쉬운 것

- 응답의 `source`는 enum 이름이 아니라 label(`"Hacker News"`)이다. 뉴스 `NewsResponse.source`처럼 화면에 보일 출처 이름을 준다. `GEEKNEWS`는 아직 쓰는 곳이 없다.
- 시각 칸 이름은 프론트 타입과 뉴스 응답에 맞춰 `date`다. HN 조회 API(`HnItemResponse.postedAt`)와는 이름이 다르다.
- `discussionLink`는 HN 조회 API처럼 늘 값이 있다. 원문 없는 Ask HN 글은 `link`와 같다. 프론트 주석("link와 같으면 null")과 다르다.
- 테스트는 시작할 때 `hn_item_tag`, `hn_item`을 `deleteAllInBatch()`로 비운다. 로컬 DB의 실제 수집 글이 결과에 섞이기 때문이다. `@Transactional`이라 테스트가 끝나면 되돌아간다.

## 한계·다음 이슈

- GeekNews 글은 아직 없다. GeekNews 키워드 태그 이슈 뒤에 블록과 목록에 합친다. GeekNews 글은 collect 도메인 데이터라 그 도메인 Service 메서드로 읽어야 한다.
- 출처를 합치면 커서 하나로 두 테이블을 이어 읽어야 한다. 그때 커서 모양(출처 구분 포함)을 다시 정한다.
