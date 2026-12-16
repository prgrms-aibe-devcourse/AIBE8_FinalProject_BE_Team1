# #129 RSS 수집 끝 이벤트를 받아 뉴스 기사 등록하기

- 이슈: #129 · 담당: 태민 · 작성일: 2026-12-16

## 한 줄 요약

RSS 수집이 끝나면 오는 `CollectCompletedEvent`를 받아, 뉴스 출처의 새 글을 뉴스 기사(news_article, article_category, news_tag)로 등록한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `RssNewsListener` (`news/listener`): 수집 끝 이벤트를 받아 글마다 `createNewsArticle`을 부른다 |
| 바뀐 것 | `NewsFeed`: `hostOf`(링크의 호스트를 소문자로 꺼냄)와 `fromLink`(기사 링크로 언론사 고르기) 추가 |
| 바뀐 것 | `NewsMapper`: `toRssNewsItem` 추가. collect의 `ArticleContent`를 news의 `RssNewsItem`으로 바꾼다 (`id` → `articleId`) |
| 바뀐 것 | `NewsDataArticleFilter`: 자체 `hostOf`를 지우고 `NewsFeed.hostOf`를 쓴다 |

## 흐름

```
CollectService.run()
  → CollectLog 저장
  → publishEvent(CollectCompletedEvent(sourceId, newArticleIds))   트랜잭션 없음, 같은 스레드
     → RssNewsListener.handle()            예외가 나면 error 로그만 남기고 끝 (수집 쪽으로 올리지 않음)
          ① newArticleIds가 비어 있으면 끝
          ② SourceService.findSource(): 출처 domain이 NEWS가 아니면 끝
               (출처가 없으면 SOURCE_NOT_FOUND_EXCEPTION → handle에서 잡음)
          ③ ArticleService.findArticleContents(): 글 내용을 한 번에 읽음
          ④ 글마다
               NewsFeed.fromLink(link): 언론사를 못 찾으면 warn 로그, "언론사 없음"으로 세고 다음 글
               NewsArticleService.createNewsArticle(): 글 하나씩 커밋
                 결과 SAVED / SKIPPED / EXCLUDED를 셈
                 예외가 나면 warn 로그, "실패"로 세고 다음 글
          ⑤ 한 줄 로그: RSS 뉴스 등록 sourceId= 저장= 건너뜀= 제외= 언론사없음= 실패=
```

## 핵심 메서드

### `RssNewsListener.handle()`

- 하는 일: 이벤트를 받아 `register()`를 부르고, 안에서 난 예외를 모두 잡아 error 로그를 남긴다.
- 왜 `@EventListener`인가: #126 기능 요청 때는 `@TransactionalEventListener(fallbackExecution = true)`로 받겠다고 했다. 그런데 현정님 구현을 보니 `CollectService.run()`이 트랜잭션 없이 이벤트를 발행한다. 그래서 트랜잭션 이벤트 리스너(발행 쪽 트랜잭션의 커밋 같은 단계에 맞춰 실행하는 리스너)를 쓸 이유가 없다고 판단했다. #92에서 정한 C안(글마다 `TransactionTemplate` REQUIRES_NEW)도 같은 이유로 쓰지 않았다.
- 왜 전체를 감싸나: 리스너는 수집 스레드에서 동기로 돈다. 예외가 밖으로 나가면 이미 끝난 수집이 실패처럼 보인다.

```java
@EventListener
public void handle(CollectCompletedEvent event) {
    try { register(event); }
    catch (RuntimeException e) { log.error("RSS 뉴스 등록 중단 sourceId={}", event.sourceId(), e); }
}
```

### `RssNewsListener.register()`의 글마다 등록

- 하는 일: 글마다 `createNewsArticle`(REQUIRED)을 try-catch로 감싸 부른다.
- 왜: 이벤트는 다시 오지 않는다. 한 글의 실패가 나머지 글을 롤백하면 그 글들은 영영 뉴스가 되지 않는다. 지금은 바깥에 트랜잭션이 없어서 `createNewsArticle`을 부를 때마다 글 하나씩 따로 커밋된다.

```java
try {
    NewsArticleCreateResult result =
            newsArticleService.createNewsArticle(feed.get(), newsMapper.toRssNewsItem(content));
    counts.merge(result.status(), 1, Integer::sum);
} catch (RuntimeException e) { log.warn("뉴스 기사 등록 실패 articleId={}", content.id(), e); failed++; }
```

### `NewsFeed.fromLink()`

- 하는 일: 기사 링크의 호스트가 언론사 도메인과 같거나 `.도메인`으로 끝나면 그 언론사를 돌려준다. `www.etoday.co.kr`은 이투데이고, `fakeetoday.co.kr`은 아니다.
- 왜(B안): 출처는 `domain == NEWS`만 보고, 언론사는 기사 링크로 고른다. 피드 url의 호스트는 쓰지 않는다.

```java
return hostOf(link).flatMap(host -> Arrays.stream(values())
        .filter(feed -> host.equals(feed.publisherDomain) || host.endsWith("." + feed.publisherDomain))
        .findFirst());
```

## 헷갈리기 쉬운 것

- 리스너는 `@Service`가 아니라 `@Component`다. 이 저장소의 Service는 클래스에 `@Transactional(readOnly = true)`를 붙인다(CONVENTION). 이 규칙이 리스너에 붙으면 리스너 전체가 읽기 전용 트랜잭션 하나가 된다. 그러면 `createNewsArticle`(REQUIRED)이 거기에 합류해서 글마다 커밋되지 않는다.
- 엔티티 생성(`NewsArticle`, `ArticleCategory`, `NewsTag`)은 매퍼로 옮기지 않았다. 매퍼는 DTO 변환용이다. 또 RSS 기사를 REALTIME 블록에 넣는 규칙이 매퍼 어노테이션 속에 숨지 않게 하려고 했다.
- 테스트(`RssNewsListenerTest`)는 `@Transactional`을 붙이지 않았다. 테스트 트랜잭션 하나에 모든 글이 들어가면 글마다 커밋되는지 확인할 수 없어서다. 넣은 행은 `@AfterEach`에서 지운다. 글 하나의 실패는 `@MockitoSpyBean`으로 `NewsArticleService`를 감싸고, 특정 articleId에서만 예외를 던지게 해서 만든다.

## 한계·다음 이슈

- `CollectService.run()`에 트랜잭션이 생기면 리스너가 그 트랜잭션 안에서 돈다. 그러면 글 하나의 실패가 수집 트랜잭션 전체를 롤백 전용으로 만든다. 그때는 `@TransactionalEventListener` + 글마다 REQUIRES_NEW로 바꿔야 한다.
- 이벤트는 메모리에만 있다. 등록 도중 서버가 죽으면 남은 글은 등록되지 않고 다시 보내 주지도 않는다.
- `NewsFeed.hostOf`를 public으로 옮겨 `NewsDataArticleFilter`와 같이 쓴다. 다만 도메인 비교 중복(`NewsDataArticleFilter.isRssSourceDomain`과 `fromLink`)은 남아 있다. 다음 리팩토링에서 합친다.
- 범위 밖: NewsData.io 기사 등록, 등록 후 목록 캐시 갱신(COLLECT-05), 같은 사건 묶기(COLLECT-04)
