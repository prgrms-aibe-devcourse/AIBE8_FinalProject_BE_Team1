# #92 RSS 뉴스 수집 끝 알림 받아 뉴스 정보와 태그 저장

- 이슈: #92, 담당: 태민, 작성일: 2026-12-09

## 한 줄 요약

RSS 뉴스 글 하나를 받아 키워드 매처로 거르고, `news_article`, `article_category`, `news_tag`를 한 트랜잭션에 저장하는 서비스를 만들었다. 수집 끝 이벤트 리스너는 공통 수집(#88) 이벤트 코드가 나온 뒤 다음 이슈에서 붙인다.

## 한 일

| 종류      | 내용                                                                                                         |
|-----------|--------------------------------------------------------------------------------------------------------------|
| 새 enum   | `NewsFeed` — RSS 뉴스 출처(ETODAY, TECHCRUNCH)마다 언론사 이름, 도메인, 수집 키워드 필요 여부를 둔다           |
| 새 클래스 | `NewsArticleService.createNewsArticle()` — 글 하나를 거르고 뉴스 정보, 카테고리, 태그를 저장한다               |
| 새 DTO    | `RssNewsItem` — 입력 (articleId, 제목, 요약, 발행 시각)                                                      |
| 새 DTO    | `NewsArticleCreateResult` — 결과 상태(SAVED, SKIPPED, EXCLUDED)와 저장된 카테고리                             |
| 바뀐 것   | `KeywordMatchResult` — `keyword` 루트에서 `keyword/dto`로 옮겼다 (서비스 결과 record는 `dto`에 두는 규칙)     |
| 테스트    | `NewsFeedTest` — 이투데이 통과 조건, TechCrunch 통과, 걸린 카테고리, 미적중 TechCrunch는 ETC                  |
| 테스트    | `NewsArticleServiceTest` — 저장, 같은 글 두 번이면 한 번만, 이투데이 키워드 없음이면 저장 없음, TechCrunch 미적중은 ETC |

## 흐름

```
(다음 이슈의 리스너가 글마다 부른다)
 → NewsArticleService.createNewsArticle(feed, item)
      ① news_article이 이미 있으면 → SKIPPED (아무것도 안 함)
      ② KeywordService.match(제목, 요약)
      ③ feed.canBecomeNews(결과)가 거짓이면 → EXCLUDED (이투데이에서 수집 키워드 없음)
      ④ news_article 저장 (블록 REALTIME, 언론사는 NewsFeed 값)
      ⑤ feed.toCategories(결과)로 article_category 저장 (아무것도 안 걸렸으면 ETC)
      ⑥ 걸린 키워드 id로 news_tag 저장
 → SAVED + 저장된 카테고리
```

## 핵심 메서드

### `NewsArticleService.createNewsArticle()`

- 하는 일: 글 하나의 뉴스 정보, 카테고리, 태그를 한 트랜잭션에 저장하고 결과를 상태로 돌려준다.
- 왜 글 하나 단위인가: 수집 끝 이벤트는 다시 오지 않는다. 묶음을 한 트랜잭션으로 묶으면 글 하나의 실패로 묶음 전체를 잃는다.
- 왜 저장 전에 있는지 보는가: 같은 글이 두 번 와도 UNIQUE 위반으로 실패하지 않고 건너뛰게 하려고.
- 왜 결과에 카테고리를 담는가: 리스너가 반복을 끝낸 뒤 카테고리를 모아 캐시를 한 번만 지우게 하려고 (COLLECT-05).
- 왜 REQUIRED(기본값)인가: NewsData.io(COLLECT-02)가 article과 news_article을 한 트랜잭션에 저장할 때 이 메서드를 그 트랜잭션 안에서 다시 쓸 수 있다.

```java
if (newsArticleRepository.existsById(item.articleId())) {
    return NewsArticleCreateResult.skipped();
}
KeywordMatchResult matchResult = keywordService.match(item.title(), item.summary());
if (!feed.canBecomeNews(matchResult)) {
    return NewsArticleCreateResult.excluded();
}
```

### `NewsFeed.canBecomeNews()`, `toCategories()`

- 하는 일: 이투데이는 수집 키워드가 걸린 글만 통과시키고(COLLECT-P07), TechCrunch는 모두 통과시킨다(COLLECT-P09). 아무 카테고리도 안 걸리면 ETC를 돌려준다(COLLECT-P23).
- 왜 enum인가: 뉴스 RSS 출처가 2개뿐이라 설정 파일보다 타입으로 두는 편이 오타를 컴파일에서 잡는다.
- ETC 규칙은 두 출처에 같은 코드로 적용되지만, 이투데이는 통과한 글에 카테고리가 항상 있어서 실제로 ETC가 되는 것은 TechCrunch뿐이다.

```java
public boolean canBecomeNews(KeywordMatchResult matchResult) {
    return !requiresCollectKeyword || matchResult.hasCollectKeyword();
}
```

## 다른 사람이 쓰는 법

- `KeywordMatchResult`의 import 경로가 `com.readme.domain.keyword.dto.KeywordMatchResult`로 바뀌었다.

## 한계, 다음 이슈

- 수집 끝 이벤트를 받는 리스너는 붙이지 않았다. 이슈 완료 조건 "수집 끝 알림을 받아 새 글의 뉴스 처리를 시작한다"는 다음 이슈로 넘긴다.
- 다음 이슈에서 붙일 리스너 설계
  - 동기 리스너 `@TransactionalEventListener(AFTER_COMMIT)`. 글마다 `TransactionTemplate`(코드로 트랜잭션 범위를 감싸는 스프링 도구)을 REQUIRES_NEW로 열고 `createNewsArticle`을 부른다. AFTER_COMMIT 시점에 REQUIRED로 참여하면 이미 끝난 트랜잭션에 묶여 저장이 커밋되지 않기 때문이다.
  - 글마다 try-catch. 실패하면 articleId와 원인을 로그로 남기고 다음 글로 넘어간다. 끝에 저장, 건너뜀, 제외, 실패 건수를 한 줄로 남긴다.
  - 반복이 끝나면 저장된 카테고리를 모아 캐시를 한 번 지운다 (COLLECT-05, 캐시 구현 전에는 자리만).
  - `@Async`를 쓰지 않는 이유: 앱이 꺼질 때 처리 중인 묶음이 사라지는데, 이벤트가 다시 오지 않는 구조라 유실을 감당할 수 없다.
- 리스너를 붙이기 전에 공통 수집 이벤트가 트랜잭션 안에서 발행되는지 확인한다. `@TransactionalEventListener`는 트랜잭션 밖에서 발행된 이벤트를 기본값(`fallbackExecution = false`)으로는 무시하므로, 밖이면 이 값을 어떻게 할지 다시 정한다.
- 이벤트로 받은 출처를 `NewsFeed`로 바꾸는 기준(피드 주소 전체 또는 호스트)도 리스너를 붙일 때 정한다.
- 매처는 `ApplicationRunner`에서 올라가서 앱 시작 직후 이벤트가 오면 매처가 없을 수 있다 (#87 한계). 리스너에서 함께 본다.
- `NewsArticle`은 id를 직접 넣어서 저장 때 merge용 SELECT가 한 번 나가고, 저장 전 검사와 조회가 겹친다. 12/24 이후 `Persistable`로 없앤다.
