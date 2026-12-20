# #214 테크 피드 키워드 구독 API

- 이슈: #214 · 담당: 지웅 · 작성일: 2026-12-20

## 한 줄 요약

로그인한 사람이 테크 피드 키워드를 10개까지 구독 · 해제하고, 구독 목록을 볼 수 있는 API 3개를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/tech-feeds/subscriptions` — 구독 한도(10)와 구독한 키워드를 구독한 순서대로 준다 |
| API | `POST /api/tech-feeds/subscriptions` `{"word"}` — 키워드 구독. 새로 구독하면 201, 이미 구독했으면 200 |
| API | `DELETE /api/tech-feeds/subscriptions/{keywordId}` — 구독 해제. 구독하지 않은 키워드여도 204 |
| 새 테이블 | `V20261218_1113__create_tech_feed_subscription.sql` — `tech_feed_subscription`(member_id · keyword_id, 둘을 묶어 유니크) |
| 새 엔티티 | `TechFeedSubscription` — 뉴스 구독과 따로 센다. 키워드는 keyword 도메인 데이터라 id만 둔다 |
| 새 클래스 | `TechFeedSubscriptionService`, `TechFeedSubscriptionRepository`, `TechFeedSubscriptionController(Docs)` |

## 흐름

```
POST /api/tech-feeds/subscriptions → TechFeedSubscriptionController.subscribe()
     → TechFeedSubscriptionService.subscribe(memberId, word)
          ① findKeyword(word): 키워드 파일에서 정규화한 단어로 찾는다 (없으면 404 KEYWORD_NOT_FOUND_EXCEPTION)
          ② 이미 구독했으면 저장하지 않고 created = false
          ③ 구독이 10개 이상이면 409 SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION
          ④ 저장하고 created = true
     → created면 201, 아니면 200 { keywordId, word }
     (단어가 비었으면 컨트롤러에서 400, 로그인하지 않았으면 401)

GET → getMySubscriptions(memberId): 구독을 id 순으로 읽고, 키워드 파일에서 단어를 붙인다
DELETE /{keywordId} → unsubscribe(memberId, keywordId): 한 번의 DELETE. 지운 행이 없어도 204
```

## 핵심 메서드

### `TechFeedSubscriptionService.subscribe()`

- 하는 일: 위 ①~④ 순서로 구독한다.
- 왜: ②를 ③보다 먼저 본다. 10개를 채운 사람이 이미 구독한 키워드를 다시 눌러도(빠른 두 번 클릭) 409가 아니라 200을 받게 하려고.
- 한도는 저장 전에 개수를 세서 막는다. 같은 사람이 거의 동시에 두 키워드를 구독하면 11개가 될 수 있지만 받아들인다 (#214).

```java
if (techFeedSubscriptionRepository.existsByMemberIdAndKeywordId(memberId, keyword.keywordId())) {
    return new TechFeedSubscribeResult(keyword.keywordId(), keyword.word(), false);
}
if (techFeedSubscriptionRepository.countByMemberId(memberId) >= LIMIT) {
    throw new BusinessException(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
}
```

### `TechFeedSubscriptionService.findKeyword()`

- 하는 일: 요청 단어와 키워드 파일의 단어를 `Keyword.normalize()`로 맞춰 비교한다. `" ai "`도 `AI`로 찾는다.
- 왜: 키워드는 keyword 도메인 데이터라 그 도메인 Service(`KeywordService.getKeywordFile()`)로만 읽는다. 키워드 파일은 메모리에 올라가 있어 DB를 다시 읽지 않는다.

## 헷갈리기 쉬운 것

- 상태 코드를 서비스 결과로 고른다. 서비스는 `TechFeedSubscribeResult(keywordId, word, created)`를 돌려주고, 컨트롤러가 `created`로 201과 200을 나눈다.
- 키워드 파일에서 빠진 키워드는 구독 목록에 보이지 않는다. 구독 행은 남아 있어 개수에는 들어간다.

## 한계·다음 이슈

- 구독한 글 모아 보기(`GET /api/tech-feeds/subscriptions/articles`)는 #246에서 한다.
- GeekNews 글은 GeekNews 키워드 태그가 생긴 뒤 더한다.
