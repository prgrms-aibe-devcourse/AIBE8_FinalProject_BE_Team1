# #168 목록 변환 매퍼 메서드와 구독 단어 길이 제한

- 이슈: #168 · 담당: 태민 · 작성일: 2026-12-15

## 한 줄 요약

서비스에서 `stream().map(...)`으로 하던 목록 변환을 매퍼의 `~List` 메서드로 옮기고, 구독 단어를 25자로 제한했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `NewsMapper.toResponseList()` 추가, `NewsListService.getNews()`가 이 메서드를 씀 |
| 바뀐 것 | `KeywordMapper.toSubscriptionItem()` 입력을 `Keyword`에서 `Subscription`으로 바꿈 |
| 바뀐 것 | `KeywordMapper.toSubscriptionItemList()` 추가, `SubscriptionService.getMySubscriptions()`가 이 메서드를 씀 |
| 바뀐 것 | `SubscribeRequest.word`에 `@Size(max = 25)` |
| 테스트 | `NewsMapperTest`, `KeywordMapperTest`(새 파일), `SubscriptionControllerTest`에 25자, 26자 경우 |

## 흐름

```
GET /api/subscriptions
  → SubscriptionService.getMySubscriptions()
       ① subscriptionRepository.findAllByMemberIdOrderByIdAsc()  키워드를 같이 읽음 (@EntityGraph)
       ② keywordMapper.toSubscriptionItemList(subscriptions)
            구독마다 toSubscriptionItem(subscription)
            keywordId ← keyword.id, word ← keyword.displayWord, category ← keyword.category, userAdded = false
  → 200 MySubscriptionsResponse

POST /api/subscriptions {"word": "..."}
  → 비었으면 400 INVALID_INPUT_EXCEPTION "구독할 단어를 입력해 주세요."
  → 25자를 넘으면 400 INVALID_INPUT_EXCEPTION "구독할 단어는 25자까지 입력해 주세요."
  → 그다음은 기존 구독 흐름
```

## 핵심 메서드

### `KeywordMapper.toSubscriptionItem()` / `toSubscriptionItemList()`

- 하는 일: 구독 하나를 응답 항목 하나로, 구독 목록을 응답 항목 목록으로 바꾼다.
- 왜: 입력을 `Subscription`으로 받아야 목록 변환을 MapStruct가 만들어 준다. 서비스가 `subscription.getKeyword()`를 꺼내 넘길 필요가 없다.
- 이름은 복수형이 아니라 "원소 변환 메서드 이름 + List"로 지었다. 어떤 원소 변환을 쓰는지 이름만 보고 안다.

```java
@Mapping(target = "keywordId", source = "keyword.id")
@Mapping(target = "word", source = "keyword.displayWord")
@Mapping(target = "category", source = "keyword.category")
@Mapping(target = "userAdded", constant = "false")
SubscriptionItem toSubscriptionItem(Subscription subscription);

List<SubscriptionItem> toSubscriptionItemList(List<Subscription> subscriptions);
```

### `SubscribeRequest.word`

- 하는 일: 25자를 넘는 단어는 서비스까지 가지 않고 400으로 끝난다.
- 왜: 키워드 컬럼은 `varchar(50)`이고, 시드에서 가장 긴 표기는 10자다. 25를 고른 이유: (작성자가 채우기)

```java
@NotBlank(message = "구독할 단어를 입력해 주세요.")
@Size(max = 25, message = "구독할 단어는 25자까지 입력해 주세요.")
private String word;
```

## 헷갈리기 쉬운 것

- MapStruct는 원소 변환 메서드가 있으면 `List<B> xxxList(List<A>)`의 구현을 자동으로 만든다. 만든 코드는 원소 변환을 하나씩 부르는 for 문이다.
- 입력의 하위 객체 값은 `source = "keyword.id"`처럼 점으로 꺼낸다. 이름이 같아도 하위 객체 안의 값은 자동으로 이어지지 않아서 `category`도 적었다.

## 범위 밖

- `KeywordService.toKeywordFile()`: 변환이 `Collectors.groupingBy()` 안의 `Collectors.mapping(keywordMapper::toKeywordItem, ...)`에 들어 있다. 목록을 통째로 넘기는 모양이 아니라서 그대로 뒀다.
- `NewsArticleService`의 `new ArticleCategory(...)`, `new NewsTag(...)`: 응답 변환이 아니라 저장할 엔티티를 만드는 코드라서 매퍼로 옮기지 않았다.

## 한계·다음 이슈

- `@Size`는 `String.length()`로 세서 이모지 하나를 2자로 센다. 공통 수집의 `@CodePointSize`와 세는 방식이 다르다.
