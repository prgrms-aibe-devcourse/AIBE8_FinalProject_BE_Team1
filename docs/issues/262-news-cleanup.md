# #262 발행 3일 지난 뉴스 기사 정리 (NEWS-05)

- 이슈: #262, 담당: 태민, 작성일: 2026-12-21

## 한 줄 요약

매일 새벽 4시에 발행 3일이 지난 뉴스 출처 글을 news_tag, article_category, news_article, article 순서로 한 트랜잭션에서 지우고, 커밋된 뒤 실시간과 뉴스 블록 캐시를 지운다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `NewsCleanupScheduler`: 매일 04:00, cutoff(지금 서울 시각 - 3일)를 정해 서비스에 넘기고, 끝나면 두 블록 캐시를 지운다 |
| 새 클래스 | `NewsCleanupService.deletePublishedBefore(cutoff)`: 뉴스 테이블 셋을 지우고 뉴스 출처마다 article을 지운다. 지운 article 수를 돌려준다 |
| 새 쿼리 | `NewsTagRepository`, `ArticleCategoryRepository`의 `deleteAllPublishedBefore(cutoff)`: `news_article.published_at < cutoff`인 기사의 행을 서브쿼리 DELETE 한 번으로 |
| 새 쿼리 | `NewsArticleRepository.deleteAllPublishedBefore(cutoff)`: `published_at < cutoff` DELETE 한 번 |
| 가져다 씀 | 현정님 #204 `ArticleService.deleteArticlesPublishedBefore(sourceId, cutoff)`, `SourceService.findEnabledSources(SourceDomain.NEWS)` |

## 흐름

```
매일 04:00 NewsCleanupScheduler.deleteOldNews()
  → cutoff = LocalDateTime.now(서울) - 3일
  → NewsCleanupService.deletePublishedBefore(cutoff)   (@Transactional, 한 트랜잭션)
       ① news_tag DELETE         (news_article.published_at < cutoff 서브쿼리)
       ② article_category DELETE (같은 서브쿼리)
       ③ news_article DELETE     (published_at < cutoff)
       ④ 켜진 뉴스 출처마다 ArticleService.deleteArticlesPublishedBefore(sourceId, cutoff)
          키워드가 안 걸려 news_article이 없는 이투데이 글도 여기서 지워진다
       → 지운 article 수
     (중간에 예외가 나면 ①~④ 모두 롤백, 예외는 스케줄러 밖으로 나간다)
  → 커밋된 뒤 NewsListCache.evict(REALTIME), evict(NEWS)
  → 로그 "발행 3일 지난 뉴스 글 N개를 지웠다 cutoff=..."
```

## 핵심 메서드

### `NewsCleanupService.deletePublishedBefore(cutoff)`

- 하는 일: 뉴스 테이블 셋을 FK 순서대로 지우고, 뉴스 출처마다 article을 지운다.
- 왜: 기준을 발행 시각으로 잡아서 #204 메서드를 그대로 쓸 수 있다. news_article의 published_at은 article 값을 복사한 것이라 두 쪽에서 같은 기사가 골라진다. id를 먼저 읽어 오지 않고 DELETE 한 번씩 보낸다.

```java
newsTagRepository.deleteAllPublishedBefore(cutoff);
articleCategoryRepository.deleteAllPublishedBefore(cutoff);
newsArticleRepository.deleteAllPublishedBefore(cutoff);
for (SourceInfo source : sourceService.findEnabledSources(SourceDomain.NEWS)) {
    deleted += articleService.deleteArticlesPublishedBefore(source.id(), cutoff);
}
```

### `NewsCleanupScheduler.deleteOldNews()`

- 하는 일: cutoff를 정하고 서비스를 부른 뒤 두 블록 캐시를 지운다.
- 왜: cutoff는 스케줄러가 정한다. #204처럼 서비스는 받은 시각과 비교만 해서 테스트에서 시각을 고정하기 쉽다.

```java
LocalDateTime cutoff = LocalDateTime.now(SEOUL).minus(RETENTION);
int deleted = newsCleanupService.deletePublishedBefore(cutoff);
newsListCache.evict(Block.REALTIME);
newsListCache.evict(Block.NEWS);
```

## 헷갈리기 쉬운 것

- **지우는 순서가 정해진 이유**: article_category와 news_tag가 news_article을 FK로 가리킨다. news_article을 먼저 지우면 FK 때문에 실패하고, ①②의 서브쿼리가 고를 기사도 사라진다. article은 FK로 가리키는 테이블이 없어서 마지막에 지운다.
- **서브쿼리 DELETE가 MySQL에서 나가는 모양**: Hibernate가 `where article_id in (select * from (select ... from news_article ...) _sub_)`처럼 한 번 더 감싸서 보낸다. 지우는 테이블과 다른 테이블을 읽으므로 동작은 같다.
- **캐시를 서비스가 아니라 스케줄러에서 지우는 이유**: 서비스 트랜잭션이 커밋된 뒤에 지워야, 커밋 전에 들어온 요청이 지울 기사를 다시 캐시에 넣지 못한다. 서비스가 실패하면 롤백돼 바뀐 게 없으므로 캐시도 지우지 않는다. 그래서 수집기처럼 finally로 지울 이유가 없다.
- **`@Modifying` JPQL DELETE**: 영속성 컨텍스트(JPA가 읽은 엔티티를 들고 있는 1차 캐시)를 거치지 않고 DB에 바로 DELETE를 보낸다. 엔티티를 하나씩 읽지 않아서 빠르지만, 같은 트랜잭션에서 이미 읽어 둔 엔티티는 지워진 줄 모른다. 이 서비스는 엔티티를 읽지 않아서 문제가 없다 (#204와 같음).
- **기준이 수집 시각에서 발행 시각으로 바뀜**: 정책 COLLECT-P32, 요구사항 NEWS-05, ERD를 발행 시각으로 고쳤다. NewsData 기사는 발행 뒤 12시간 이상 늦게 들어오므로 수집 뒤 2일 정도에 지워진다.
- **롤백 테스트는 테스트 클래스에 `@Transactional`을 붙이지 않는다**: 붙이면 서비스가 테스트의 트랜잭션에 합류해서, 예외 뒤에도 같은 트랜잭션 안에서는 앞에서 지운 행이 지워진 채로 보인다. 그래서 `NewsCleanupServiceTest`는 실제로 커밋하고 `@AfterEach`에서 직접 지운다. cutoff는 2000-01-01로 잡아 로컬 DB의 실제 기사가 섞이지 않게 했다.

## 한계·다음 이슈

- 켜진 뉴스 출처만 받아서, 나중에 꺼진 출처의 옛 article은 지워지지 않는다. news_article, 태그, 카테고리는 출처와 상관없이 지워지므로 그 article은 뉴스 목록에 안 나오는 글로 남는다. 지금은 뉴스 출처 셋이 모두 켜져 있다.
- `news_article.published_at` 단독 인덱스가 없어서, `published_at < cutoff` 조건은 news_article 전체를 훑는다. `idx_news_article_list`(block, is_representative, published_at)는 published_at이 세 번째 칸이라 이 조건만으로는 쓰이지 않는다. 3일치만 남는 테이블이라 작아서 두었다.
- 사건(news_event) 정리는 하지 않는다. 대표 재선정과 빈 사건 삭제는 사건 묶기 때 넣는다. 지금은 사건 묶기가 없어 모든 기사가 대표다.
- 04:00 스케줄러가 실제로 도는 것은 확인하지 않았다. 서비스 테스트와 스케줄러 목 테스트, 시작 로그까지만 확인했다.
