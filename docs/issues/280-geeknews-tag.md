# #280 GeekNews 글 키워드 태그 저장과 7일 정리

- 이슈: #280 · 담당: 지웅 · 작성일: 2026-12-22

## 한 줄 요약

새로 수집된 GeekNews 글에 키워드 태그(geeknews_tag)를 붙이고, 발행 7일이 지난 GeekNews 태그와 글을 매일 지운다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 테이블 | `geeknews_tag` — 글 id, 키워드 id, 글의 발행 시각. (keyword_id, article_id) 유니크, published_at 인덱스, FK 없음 |
| 새 클래스 | `GeekNewsTagListener` — 수집 완료 이벤트를 받아 새 GeekNews 글에 태그를 붙인다 |
| 새 클래스 | `GeekNewsTagService` — 태그 저장(`createTags`)과 7일 정리(`deletePublishedBefore`) |
| 새 클래스 | `GeekNewsCleanupScheduler` — 매일 4시에 7일 정리를 부른다 (COLLECT-14) |

collect · keyword 도메인 코드는 고치지 않았다. 이미 있는 Service 메서드만 부른다.

## 흐름

태그 저장

```
CollectService.run() — RSS·Atom 출처 수집이 끝나면 CollectCompletedEvent(sourceId, newArticleIds) 발행
  → GeekNewsTagListener.handle()
       ① 새 글이 없으면 끝
       ② SourceService.findSource(sourceId).domain()이 TECH_FEED가 아니면 끝
       ③ ArticleService.findArticleContents(newArticleIds) — 제목·요약·발행 시각 읽기
       ④ GeekNewsTagService.createTags()
            글마다 KeywordService.match(제목, 요약) → 걸린 키워드마다 GeekNewsTag 저장
       어디서든 RuntimeException이 나면 로그만 남긴다 (수집은 그대로 끝난다)
```

7일 정리

```
GeekNewsCleanupScheduler.deleteOldArticles() — 매일 04:00
  → cutoff = 서울 시각 기준 지금 - 7일
  → GeekNewsTagService.deletePublishedBefore(cutoff)  — 한 트랜잭션
       ① geeknews_tag에서 published_at < cutoff 삭제
       ② 켜진 TECH_FEED 출처마다 ArticleService.deleteArticlesPublishedBefore(sourceId, cutoff)
       글 삭제가 실패하면 ①도 롤백된다
```

## 핵심 메서드

### `GeekNewsTagListener.tag()`

- 하는 일: 테크 피드 출처의 새 글만 골라 태그 저장을 맡긴다.
- 왜: RssCollector와 Source를 고치지 않고, 뉴스의 `RssNewsListener`와 같은 이벤트를 받는다. 테크 피드 출처 중 이 이벤트를 내는 것은 GeekNews뿐이다. HN은 API 수집이라 이벤트를 내지 않는다.

```java
if (event.newArticleIds().isEmpty()) return;
if (sourceService.findSource(event.sourceId()).domain() != SourceDomain.TECH_FEED) return;
int saved = geekNewsTagService.createTags(articleService.findArticleContents(event.newArticleIds()));
```

### `GeekNewsTagService.createTags()`

- 하는 일: 글마다 걸린 키워드를 찾아 (글, 키워드, 발행 시각) 태그를 저장한다.
- 왜: 발행 시각을 태그에 함께 두면 7일 정리 때 article 테이블을 읽지 않고 태그만으로 지울 수 있다.

```java
contents.stream()
        .flatMap(content -> keywordService.match(content.title(), content.summary()).keywordIds().stream()
                .map(keywordId -> new GeekNewsTag(content.id(), keywordId, content.publishedAt())))
```

### `GeekNewsTagService.deletePublishedBefore()`

- 하는 일: 태그를 먼저 지우고, 같은 기준 시각으로 GeekNews 글을 지운다.
- 왜: 뉴스 정리(`NewsCleanupService`)처럼 데이터 주인 도메인이 자기 정리를 맡는다. GeekNews를 이름으로 찾지 않고 켜진 TECH_FEED 출처를 모두 돈다. HN 글은 article이 아니라 hn_item에 있어서 HN 출처는 지워지는 글이 0개다.

```java
geekNewsTagRepository.deleteAllPublishedBefore(cutoff);
for (SourceInfo source : sourceService.findEnabledSources(SourceDomain.TECH_FEED)) {
    deleted += articleService.deleteArticlesPublishedBefore(source.id(), cutoff);
}
```

## 헷갈리기 쉬운 것

- FK를 걸지 않은 이유: 글은 collect 도메인 테이블이다. FK가 있으면 collect가 GeekNews 글을 지울 때 techfeed 태그 때문에 삭제가 실패한다. 대신 글이 먼저 지워지면 태그만 남을 수 있는데, 그 태그도 같은 7일 기준으로 지워진다.

## 한계·다음 이슈

- 리스너가 생기기 전에 저장된 GeekNews 글에는 태그가 없다. 7일 안에 정리되어 새 글로 바뀐다.
- 구독한 글 블록·목록 API(#246)에 GeekNews 글을 합치는 일은 다음 이슈에서 한다. 두 테이블(hn_item, article)을 한 커서로 이어 읽는 설계가 필요하다.
- 정리 스케줄러가 실제 04:00에 도는 것은 확인하지 못했다. 정리 동작은 테스트로 확인했다.
