# #207 NewsData 기사를 뉴스 기사로 등록

- 이슈: #207, 담당: 태민, 작성일: 2026-12-18

## 한 줄 요약

article에 저장된 NewsData 기사 하나를 NEWS 블록 뉴스 기사로 등록하는 `createNewsDataArticle`을 만들었다. RSS 등록과 겹치는 과정은 private 공통 메서드로 뺐다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 메서드 | `NewsArticleService.createNewsDataArticle(NewsDataNewsItem)` — NewsData 기사를 news_article, article_category, news_tag에 저장 |
| 새 클래스 | `NewsDataNewsItem` — 등록에 필요한 값(articleId, 제목, 요약, 언론사 이름과 도메인, 발행 시각)만 담은 record |
| 새 메서드 | `NewsDataArticle.publisherDomain()`, `publisherName()` — NewsData 응답에서 언론사 정보를 정함 |
| 바뀐 것 | `NewsMapper` — `toNewsArticle(NewsFeed, RssNewsItem)`, `toNewsDataNewsItem`, `toNewsArticle(NewsDataNewsItem)` 추가. 엔티티 생성을 서비스에서 매퍼로 옮김 |
| 바뀐 것 | `NewsFeed.toCategories` 삭제 → `NewsArticleService.toCategories`로 이동 (RSS와 NewsData가 같이 씀) |
| 바뀐 것 | `ErrorCode.NEWSDATA_LINK_INVALID_EXCEPTION` 추가 (502) |

## 흐름

```
(다음 이슈의 수집기) article 저장 후
  → NewsMapper.toNewsDataNewsItem(articleId, NewsDataArticle)
       publisherDomain: source.url 호스트 → 없으면 기사 url 호스트 → 소문자, 앞 www.만 제거
                        (둘 다 호스트가 없으면 NEWSDATA_LINK_INVALID_EXCEPTION, 502)
       publisherName:   source.name 앞뒤 공백 제거 → 없거나 비면 publisherDomain
       publishedAt:     UTC → 서울 시각 (UTC 형식이 아니면 NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION, 502)
  → NewsArticleService.createNewsDataArticle(item)
       → NewsMapper.toNewsArticle(item)  (block = NEWS)
       → register(...)
            ① 이미 등록된 articleId면 SKIPPED
            ② 키워드 매칭 (NewsData는 버리지 않음)
            ③ news_article 저장
            ④ 걸린 카테고리 저장, 하나도 없으면 ETC
            ⑤ 걸린 키워드를 news_tag로 저장
       → NewsArticleCreateResult.saved(categories)
```

## 핵심 메서드

### `NewsArticleService.register()`

- 하는 일: 중복 확인, 키워드 매칭, 저장을 RSS와 NewsData가 같이 쓴다. 공개 메서드는 만든 엔티티와 "뉴스가 될 수 있는지" 조건만 다르게 넘긴다.
- 왜: 기존 `createNewsArticle`은 `NewsFeed` enum에 묶여 있어 NewsData를 넣을 수 없었다. 같은 저장 과정을 두 벌 두지 않으려고 뺐다.

```java
return register(newsArticle, item.title(), item.summary(), feed::canBecomeNews);   // RSS
return register(newsArticle, item.title(), item.summary(), matchResult -> true);   // NewsData
```

### `NewsDataArticle.publisherDomain()`

- 하는 일: source.url 호스트를 쓰고, 없으면 기사 url 호스트를 쓴다. 앞의 `www.`만 뗀다.
- 왜: 기사 url 호스트를 쓰면 같은 언론사가 하위 도메인마다 다른 언론사로 갈린다. `m.`, `news.` 같은 하위 도메인은 규칙 없이 자르면 다른 언론사가 합쳐질 수 있어 그대로 둔다.

```java
String host = NewsFeed.hostOf(sourceUrl)
        .or(() -> NewsFeed.hostOf(url))
        .orElseThrow(() -> new BusinessException(ErrorCode.NEWSDATA_LINK_INVALID_EXCEPTION, ...));
return host.startsWith(WWW_PREFIX) ? host.substring(WWW_PREFIX.length()) : host;
```

## 다른 사람이 쓰는 법

- 수집기에서 article을 저장한 뒤 `newsMapper.toNewsDataNewsItem(articleId, article)`로 바꿔 `createNewsDataArticle`에 넘긴다.
- 키워드가 안 걸려도 ETC로 저장된다. NewsData는 요청할 때 이미 제목 키워드 조건을 걸기 때문에, 안 걸리는 건 매처와의 표기 차이다.

## 헷갈리기 쉬운 것

- `Predicate<T>`: 값 하나를 받아 true/false를 돌려주는 함수형 인터페이스. `feed::canBecomeNews`처럼 메서드 참조나 람다로 넘긴다.
- `Optional.or()`: 값이 비어 있을 때만 다른 Optional을 대신 쓴다. `orElse`와 달리 결과가 여전히 Optional이다.

## 한계·다음 이슈

- 수집기에서 이 메서드를 부르는 연결, 트랜잭션 범위, savedCount 집계, evict(Block.NEWS)는 다음 이슈에서 한다.
- 링크로 출처 간 중복을 거르는 것도 다음 이슈다.
- `ArticleCategory`, `NewsTag`는 아직 서비스에서 `new`로 만든다. 엔티티 생성을 매퍼로 통일하는 건 다음 리팩토링 이슈에서 한다.
