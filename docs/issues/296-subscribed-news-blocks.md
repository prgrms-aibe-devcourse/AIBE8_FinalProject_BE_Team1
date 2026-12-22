# #296 구독한 기사를 키워드별 블록과 키워드별 목록으로 주기 (KEYWORD-05)

- 이슈: #296, 담당: 태민, 작성일: 2026-12-22

## 한 줄 요약

구독한 기사 파일을 테크 피드(#246)와 같은 모양으로 그리도록, 구독한 키워드마다 대표 기사 5개와 전체 수를 주는 블록 API와, 키워드 하나의 대표 기사를 20개씩 주는 목록 API를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 API | `GET /api/news/subscriptions/blocks`: `List<NewsSubscribedBlockResponse>` |
| 새 API | `GET /api/news/subscriptions/{keywordId}/articles?cursor=`: `CursorResponse<NewsResponse>` |
| 새 응답 | `NewsSubscribedBlockResponse(keywordId, word, totalCount, articles)` |
| 새 쿼리 | `NewsArticleRepository.countSubscribed(keywordId)`: 그 키워드 태그가 붙은 대표 기사 수 |
| 새 메서드 | `SubscriptionService.isSubscribed(memberId, keywordId)` |
| 새 에러 | `SUBSCRIPTION_NOT_FOUND_EXCEPTION` (404, "구독하지 않은 키워드입니다.") |
| 그대로 | 옛 `GET /api/news/subscriptions` |

## 흐름

```
GET /api/news/subscriptions/blocks   (비로그인 401)
  → NewsListService.getSubscribedBlocks(memberId)
  → SubscriptionService.getMySubscriptions(memberId).subscriptions()   (구독 순서, 단어)
  → 키워드마다
       countSubscribed(keywordId)                                      → totalCount
       findSubscribed(List.of(keywordId), 첫 커서, Limit 5)             → articles
  → 구독이 없으면 []

GET /api/news/subscriptions/{keywordId}/articles?cursor=   (비로그인 401)
  → NewsListService.getKeywordNews(memberId, keywordId, cursor)
  → NewsCursor.decode(cursor)              틀리면 400 NEWS_INVALID_CURSOR_EXCEPTION
  → isSubscribed(memberId, keywordId)      아니면 404 SUBSCRIPTION_NOT_FOUND_EXCEPTION
  → findSubscribed(List.of(keywordId), 커서, Limit 21)
  → toCursorResponse: 20개, 21번째가 있으면 hasNext와 nextCursor
```

## 핵심 메서드

### `NewsListService.getSubscribedBlocks(memberId)`

- 하는 일: 구독한 키워드마다 블록 하나를 내 구독 목록 순서로 만든다.
- 왜: 파일을 열 때 요청 한 번으로 모든 블록과 정확한 "N개 더 보기" 수를 주기 위해서다. 테크 피드와 API 모양을 맞췄다 (설계 결정 댓글 0번).

```java
return subscriptionService.getMySubscriptions(memberId).subscriptions().stream()
        .map(keyword -> new NewsSubscribedBlockResponse(
                keyword.keywordId(), keyword.word(),
                newsArticleRepository.countSubscribed(keyword.keywordId()),
                newsMapper.toResponseList(newsArticleRepository.findSubscribed(
                        List.of(keyword.keywordId()), first.publishedAt(), first.articleId(), Limit.of(BLOCK_SIZE)))))
        .toList();
```

### `NewsListService.getKeywordNews(memberId, keywordId, cursor)`

- 하는 일: 구독한 키워드 하나의 대표 기사를 최신순 20개씩 준다.
- 왜: 주소가 "내 구독의 키워드"라서 구독하지 않은 키워드는 404다. 테크 피드와 같은 규칙이다.

```java
NewsCursor cursor = NewsCursor.decode(cursorValue);
if (!subscriptionService.isSubscribed(memberId, keywordId)) {
    throw new BusinessException(ErrorCode.SUBSCRIPTION_NOT_FOUND_EXCEPTION);
}
```

### `NewsArticleRepository.countSubscribed(keywordId)`

- 하는 일: `findSubscribed`와 같은 조건에서 커서와 정렬만 뺀 COUNT.
- 왜: "N개 더 보기"를 눌렀을 때 실제로 받는 기사 수와 같아야 한다.

## 헷갈리기 쉬운 것

- **totalCount는 태그 수가 아니라 대표 기사 수**: 사건 묶기(#279)로 묶인 기사는 대표가 아니라 목록에 안 나오지만, 키워드 태그는 그대로 붙어 있다. 태그 수를 세면 totalCount가 목록보다 커진다. 테크 피드는 사건 묶기가 없어서 태그 수로 세도 글 수와 같다.
- **커서를 구독 확인보다 먼저 푼다**: 틀린 커서는 구독 여부와 상관없이 항상 400이다. 테스트는 구독하지 않은 키워드에 틀린 커서를 보내 400이 먼저 나고 `isSubscribed`가 불리지 않는 것을 확인한다.
- **블록 순서와 단어는 `getMySubscriptions` 그대로**: 키워드 도메인 응답의 순서(구독 id 오름차순)와 단어를 쓴다. 그 응답을 바꾸면 블록의 순서와 단어도 같이 바뀌니 같이 봐야 한다.
- **#252의 `findSubscribed`를 키워드 하나로 재사용**: `keywordIds IN`을 받는 쿼리에 `List.of(keywordId)`를 넘긴다. 정렬과 커서 조건이 옛 구독 목록과 같고, 다음 커서도 같은 `subscribedNextCursor`(구간 0)로 만든다.
- **한 기사가 구독한 키워드 둘에 걸리면 두 블록에 다 나온다**: 블록은 키워드마다 따로 조회한다. 옛 API는 키워드를 한꺼번에 조회해서 한 번만 나온다.

## 한계·다음 이슈

- 옛 `GET /api/news/subscriptions`와 `SubscriptionService.findSubscribedKeywordIds`는 프론트가 새 API로 바뀐 뒤 다음 이슈에서 지운다.
- 블록 API의 쿼리는 1 + 키워드 수 x 2번이다. 구독이 최대 10개라 많아야 21번이다. 캐시는 없다.
