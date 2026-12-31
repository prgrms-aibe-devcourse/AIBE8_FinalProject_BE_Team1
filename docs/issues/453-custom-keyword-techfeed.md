# #453 직접 쓴 단어로 테크 피드 키워드 구독

- 이슈: #453 · 담당: 태민 · 작성일: 2026-12-31

## 한 줄 요약

테크 피드에서도 키워드 파일에 없는 단어를 직접 써서 구독할 수 있고, 저장돼 있던 HN 글과 GeekNews 글에도 태그가 붙는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/tech-feeds/subscriptions` — 없는 단어는 새로 등록해 구독하고, 별칭으로 써도 구독한다 |
| API | `GET /api/tech-feeds/subscriptions` — 응답에 `userAdded` 추가. 직접 쓴 단어도 나온다 |
| API | `GET /api/tech-feeds/subscriptions/blocks` — 직접 쓴 단어의 블록도 나온다 |
| 새 클래스 | `TechFeedKeywordListener` — 새 단어가 등록되면 저장된 글에 태그를 붙인다 |
| 새 메서드 | `HnItemService.tagSavedItems()` — 저장돼 있는 HN 글 전체에서 찾는다 |
| 새 메서드 | `GeekNewsTagService.tagSavedArticles()` — 최근 7일 GeekNews 글에서 찾는다 |
| 새 메서드 | `KeywordService.findKeywords()` — 키워드 id로 기본 키워드와 회원이 쓴 단어를 함께 읽는다 |

## 흐름

```
POST /api/tech-feeds/subscriptions
 → TechFeedSubscriptionService.subscribe()     한 트랜잭션
     ① KeywordService.findOrRegister()          (#449)
          등록할 수 없는 단어면 400
          새로 등록했으면 KeywordRegisteredEvent 발행
            → NewsKeywordListener: 최근 3일 뉴스 기사에 태그
            → TechFeedKeywordListener: HN 글 전체와 최근 7일 GeekNews 글에 태그
     ② 이미 구독했으면 200
     ③ 구독이 10개면 409 → 단어와 태그도 함께 취소된다
     ④ 구독을 저장하고 201
 → 커밋 → 비교 목록을 다시 불러온다
```

## 핵심 메서드

### `TechFeedSubscriptionService.findSubscribedKeywords()`

- 하는 일: 구독한 키워드를 구독한 순서대로 준다. 내 구독 목록과 블록이 같이 쓴다
- 왜: 전에는 공개 키워드 파일에서 단어를 찾았는데, 거기에는 회원이 쓴 단어가 없어 빠졌다. 그래서 키워드 id로 직접 읽는다

### `GeekNewsTagService.tagSavedArticles()`

- 하는 일: 최근 7일 GeekNews 글을 100개씩 읽으며 단어가 들어 있는 글에 태그를 붙인다
- 왜: `ArticleService.findLatestArticles()`가 한 번에 100개까지만 준다. collect 코드를 고치지 않고 커서로 이어서 읽는다

## 헷갈리기 쉬운 것

- 새 단어를 뉴스에서 등록하든 테크 피드에서 등록하든 두 곳의 글에 모두 태그가 붙는다. 다른 쪽에서 나중에 구독해도 바로 글이 보인다.
- 구독 목록은 뉴스와 테크 피드가 따로다. 한도도 각각 10개다.

## 한계·다음 이슈

- 나중에 기본 키워드나 별칭을 추가할 때 `USER` 단어와 겹치는지 확인해야 한다.
- HN 글은 제목만 비교한다. 영어 제목이 많아 한글로 쓴 단어는 거의 걸리지 않는다.
- 태그를 붙이는 순간과 비교 목록을 다시 불러오는 순간 사이에 저장된 글에는 새 단어의 태그가 붙지 않을 수 있다.
