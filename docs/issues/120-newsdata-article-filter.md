# #120 NewsData.io 기사 정제와 거르기

- 이슈: #120 · 담당: 태민 · 작성일: 2026-12-11

## 한 줄 요약

NewsData.io에서 받은 기사의 제목과 요약에서 HTML을 지우고, 저장하면 안 되는 기사를 이유별로 세어 수집 기록에 중복과 건너뜀으로 나눠 남긴다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `NewsDataArticleCleaner` — 제목과 요약의 HTML 태그를 지운다. 링크의 `utm_*` 파라미터만 지우는 메서드도 있다 |
| 새 클래스 | `NewsDataArticleFilter` — 기사를 버릴 이유가 있으면 돌려준다 |
| 새 enum | `NewsDataSkipReason` — 버린 이유. `duplicate`(중복으로 셀지) 값을 가진다 |
| 바뀐 것 | `NewsDataCategoryResult` — 이유별 버린 기사 수 `skipped` 추가 |
| 바뀐 것 | `NewsDataCollector` — 받은 기사를 정리하고 거른 뒤, `CollectResult`에 중복과 건너뜀 수를 채운다 |

## 흐름

```
NewsDataCollector.collectCategory()
→ newsDataClient.fetchNews(query, page)   (#107과 같음)
→ 받은 기사마다
     ① newsDataArticleCleaner.clean(raw)
          제목: jsoup으로 태그와 엔티티를 풀고 앞뒤 공백 정리
          요약: SummaryCleaner.clean() (RSS와 같은 정리). 태그뿐이면 null
     ② newsDataArticleFilter.check(article)   위에서부터 처음 걸리는 이유 하나
          요약이 비었다                       → NO_SUMMARY
          링크에서 host를 못 꺼낸다            → INVALID_LINK
          host가 RSS 출처 도메인(또는 하위)    → RSS_SOURCE_DOMAIN (중복 1단계)
          발행 시각이 없거나 UTC가 아니다      → INVALID_PUBLISHED_AT
     ③ 이유가 있으면 skipped[이유] += 1   (카테고리마다 새로 센다)
→ 카테고리 결과 로그에 skipped를 함께 남긴다
→ collect()의 toCollectResult()
     duplicate가 true인 이유(RSS_SOURCE_DOMAIN) → 중복 수
     나머지 이유                               → 건너뜀 수
     → CollectResult(0, 중복, 건너뜀)   (저장은 아직 없어 저장 수는 0)
```

## 핵심 메서드

### `NewsDataArticleFilter.check(article)`

- 하는 일: 버릴 이유를 하나 돌려준다. 통과하면 빈 값이다.
- 왜: 요약이 없는 기사는 버린다(COLLECT-P18, 이유는 작성자가 채우기). 이투데이와 TechCrunch는 RSS로 이미 받으므로 NewsData.io로 온 같은 언론사 기사는 중복으로 본다(COLLECT-P37). 출처 도메인은 `NewsFeed.publisherDomain`에서 읽어 RSS 출처가 늘면 같이 늘어난다.

```java
if (isRssSourceDomain(host.get())) {
    return Optional.of(RSS_SOURCE_DOMAIN);
}
if (!hasValidPublishedAt(article)) {
    return Optional.of(INVALID_PUBLISHED_AT);
}
```

### `NewsDataArticleCleaner.removeTrackingParams(url)`

- 하는 일: 쿼리 파라미터 중 `utm_`으로 시작하는 것만 지운다. 다른 파라미터의 순서, fragment, 퍼센트 인코딩은 그대로 둔다.
- 왜: 기사 번호를 쿼리에 넣는 언론사가 있어 쿼리스트링을 통째로 지우면 다른 기사가 같은 링크가 된다(COLLECT-P16).

```java
uri.getQueryParams().forEach((name, values) -> {
    if (!name.startsWith("utm_")) {
        kept.put(name, values);
    }
});
```

### `NewsDataCollector.toCollectResult(results)`

- 하는 일: 카테고리별 이유별 수를 모아 중복과 건너뜀으로 나눈다.
- 왜: collect_log는 중복과 건너뜀을 따로 적는다. 이유마다 `duplicate` 값을 두면 이유가 늘어도 이 메서드는 바뀌지 않는다.

```java
if (entry.getKey().isDuplicate()) {
    duplicate += entry.getValue();
} else {
    skipped += entry.getValue();
}
```

## 헷갈리기 쉬운 것

- `EnumMap`: 키가 enum인 Map. enum 선언 순서로 들어 있어 로그가 늘 같은 순서로 찍힌다.
- `skipped.merge(이유, 1, Integer::sum)`: 키가 없으면 1을 넣고, 있으면 기존 값에 1을 더한다.
- 발행 시각 확인은 `toSeoulPublishedAt()`을 불러 예외가 나는지만 본다. 변환한 값은 아직 쓰지 않는다.

## 한계·다음 이슈

아래는 이번 범위에서 뺐다. 모두 현정님의 article Service 메서드가 생긴 뒤 저장과 함께 붙인다.

- 중복 2단계: 같은 링크 글이 이미 있는지 조회(`existsByLink`)
- article, news_article, 태그 저장. 그래서 `CollectResult`의 저장 수는 0이다
- `removeTrackingParams()`를 수집 흐름에 연결. 지금 `clean()`은 링크를 바꾸지 않는다
- 발행 시각 변환(`toSeoulPublishedAt()`) 결과를 저장 값으로 쓰는 호출
