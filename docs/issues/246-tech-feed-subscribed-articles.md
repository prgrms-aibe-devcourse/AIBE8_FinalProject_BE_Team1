# #246 테크 피드 구독한 글 모아 보기 API

- 이슈: #246 · 담당: 지웅 · 작성일: 2026-12-21

## 한 줄 요약

구독한 키워드가 붙은 테크 피드 글을 출처 구분 없이 한 목록으로, 최신순 최대 200개 주는 API를 만들었다. 지금은 Hacker News 글만 담는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/tech-feeds/subscriptions/articles` — 구독 키워드 글 배열. 작성 시각 최신순(같으면 id 큰 순), 커서 없이 최대 200개 |
| 새 응답 | `TechFeedArticleResponse(source, title, link, discussionLink, postedAt)` — HN · GeekNews 글을 같은 모양으로 담는다 |
| 새 enum | `TechFeedSource`(HACKER_NEWS, GEEKNEWS) — 글의 출처 |
| 새 쿼리 | `HnItemRepository.findSubscribedItems(keywordIds, limit)` — 구독 키워드 태그가 하나라도 붙은 HN 글 |
| 바뀐 것 | `HnItemMapper.toArticleResponse()`, `TechFeedSubscriptionService.getSubscribedArticles()`, 컨트롤러 · Docs에 API 추가 |

## 흐름

```
GET /api/tech-feeds/subscriptions/articles → TechFeedSubscriptionController.getSubscribedArticles()
     → TechFeedSubscriptionService.getSubscribedArticles(memberId)
          ① 내 구독에서 keywordId를 모은다
          ② 구독이 없으면 쿼리 없이 []
          ③ findSubscribedItems(keywordIds, Limit.of(200))로 HN 글을 읽는다
          ④ HnItemMapper.toArticleResponse()로 source = HACKER_NEWS를 붙인다
     → 200 [ { source, title, link, discussionLink, postedAt }, ... ]
     (로그인하지 않았으면 401)
```

## 핵심 메서드

### `HnItemRepository.findSubscribedItems()`

- 하는 일: 구독 키워드 태그가 하나라도 붙은 HN 글을 최신순으로 `limit`개 읽는다.
- 왜: 태그 테이블과 join하면 태그가 두 개 붙은 글이 두 번 나온다. `exists`로 거르면 글 하나가 한 번만 나온다. 정렬에 id를 더해 작성 시각이 같아도 순서가 늘 같다.

```java
select h from HnItem h
where exists (select 1 from HnItemTag t where t.hnItem = h and t.keywordId in :keywordIds)
order by h.postedAt desc, h.id desc
```

### `TechFeedSubscriptionService.getSubscribedArticles()`

- 하는 일: 위 ①~④ 순서로 모아 보기 목록을 만든다.
- 왜: 구독이 없을 때 빈 `in ()`을 DB에 보내지 않으려고 먼저 빈 목록을 돌려준다. 블록으로 나누지 않고 한 번에 주기로 해서 커서 없이 200개로 자른다.

```java
if (keywordIds.isEmpty()) {
    return List.of();
}
return hnItemRepository.findSubscribedItems(keywordIds, Limit.of(MAX_ARTICLES)).stream()
        .map(hnItemMapper::toArticleResponse)
        .toList();
```

## 헷갈리기 쉬운 것

- 응답에 `source`를 미리 넣었다. GeekNews 글을 합쳐도 프론트가 받는 모양이 바뀌지 않게 하려고. `GEEKNEWS` 값은 아직 쓰는 곳이 없다.
- 테스트는 시작할 때 `hn_item_tag`, `hn_item`을 `deleteAllInBatch()`로 비운다. 로컬 DB에 실제 수집한 글이 있으면 결과에 섞이기 때문이다. `@Transactional`이라 테스트가 끝나면 되돌아간다.

## 한계·다음 이슈

- GeekNews 글은 아직 없다. GeekNews 키워드 태그 이슈 뒤에 같은 목록에 합친다. GeekNews 글은 collect 도메인 데이터라 그 도메인 Service 메서드로 읽어야 한다.
- 200개보다 오래된 글은 볼 수 없다. 커서가 없어서 다음 페이지도 없다.
