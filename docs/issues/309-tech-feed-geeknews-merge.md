# #309 구독한 글 블록·목록에 GeekNews 글 합치기

- 이슈: #309 · 담당: 지웅 · 작성일: 2026-12-23

## 한 줄 요약

구독한 글 블록과 키워드 글 목록에 HN 글과 GeekNews 글이 섞여 최신순으로 나온다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/tech-feeds/subscriptions/blocks` — totalCount가 HN · GeekNews 태그 수의 합이고, 최신 5개에 두 출처가 섞인다 |
| API | `GET /api/tech-feeds/subscriptions/{keywordId}/articles?cursor=` — 두 출처를 섞어 최신순 20개씩. 커서 모양이 바뀌었다 |
| 새 클래스 | `TechFeedArticleCursor` — (시각, 출처, id) 커서. `HnItemCursor`를 바꾼 것 |
| 새 클래스 | `GeekNewsMapper` — GeekNews 글을 `TechFeedArticleResponse`로 바꾼다 |
| 바뀐 것 | `GeekNewsTagRepository` — `findKeywordTags`(커서 조회), `countByKeywordId` 추가 |

## 흐름

```
GET /{keywordId}/articles?cursor=
  → TechFeedSubscriptionService.getKeywordArticles()
       ① TechFeedArticleCursor.decode(cursor) — 틀리거나 옛 (시각, id) 커서면 400
       ② 구독하지 않은 키워드면 404
       ③ findKeywordArticles(keywordId, cursor, 20)
            - HN: hnItemRepository.findKeywordItems(시각, idBoundFor(HACKER_NEWS)) 21개
            - GeekNews: geekNewsTagRepository.findKeywordTags(시각, idBoundFor(GEEKNEWS)) 21개
            - 두 목록의 자리(시각, 출처, id)를 LATEST_FIRST로 정렬해 21개까지 → 20개 넘으면 hasNext
            - 페이지 안 GeekNews id로 ArticleService.findArticleContents() — 글이 없으면 그 자리는 뺀다
  → CursorResponse(items, nextCursor, hasNext)

GET /blocks
  → 구독한 키워드마다 HN 태그 수 + GeekNews 태그 수, findKeywordArticles(첫 커서, 5).items()
```

## 핵심 메서드

### `TechFeedArticleCursor.idBoundFor()`

- 하는 일: 커서와 같은 시각의 글 중, 출처마다 "이 id보다 작은 글만 읽는다"는 경계를 정한다.
- 왜: 두 테이블을 하나의 순서(시각 내림차순 → GeekNews 먼저 → id 내림차순)로 이어 읽어야 한다. 출처마다 경계를 바꾸면 기존 쿼리 모양(`시각 < ? or (시각 = ? and id < ?)`)을 그대로 쓸 수 있다.

```java
int order = Integer.compare(SAME_TIME_ORDER.indexOf(target), SAME_TIME_ORDER.indexOf(source));
if (order == 0) return id;                            // 같은 출처: 커서 다음부터
return order > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;   // 뒤 출처: 같은 시각 전부, 앞 출처: 이미 다 읽음
```

### `TechFeedSubscriptionService.findKeywordArticles()`

- 하는 일: 출처마다 size + 1개를 읽어 합치고, 앞에서 size개를 자른 뒤 글 내용을 채운다.
- 왜: 합친 순서에서 size + 1번째가 있는지로 hasNext를 안다. 다음 커서와 hasNext는 **태그(자리) 기준**으로 먼저 정하고 글 내용은 나중에 채운다. 그래서 글이 지워져 태그만 남은 GeekNews 글을 빼도 다음 페이지가 맞게 이어진다. 그 페이지는 20개보다 적을 수 있다.

```java
List<TechFeedArticleCursor> positions = Stream.concat(hn..., geekNews...)
        .sorted(TechFeedArticleCursor.LATEST_FIRST).limit(size + 1).toList();
boolean hasNext = positions.size() > size;
String nextCursor = hasNext ? page.getLast().encode() : null;
```

### `GeekNewsTagRepository.findKeywordTags()`

- 하는 일: 키워드가 붙은 GeekNews 태그를 (published_at, article_id) 커서로 읽는다.
- 왜: 글은 collect 도메인의 article이라 join하지 않는다. #280에서 태그에 발행 시각을 함께 저장해 두어서 태그만으로 정렬·커서가 된다.

## 다른 사람이 쓰는 법

- 프론트: 커서는 그대로 받아서 다시 보내면 된다. 모양이 (시각, 출처, id)로 바뀌어 예전 커서는 400이다.
- GeekNews 글: `source: "GeekNews"`, `content`는 요약, `discussionLink`는 null, `id`는 article id다. HN 글과 id가 겹칠 수 있으니 (source, id)로 구분한다.

## 한계·다음 이슈

- 로그인 없이 보는 GeekNews 목록(`GET /api/public/tech-feeds/geeknews/articles`, FEED-02)은 아직 없다.
- 실제 데이터에는 태그만 남은 글, 두 출처가 같은 시각인 글이 없어서 이 두 경우는 테스트로만 확인했다.
