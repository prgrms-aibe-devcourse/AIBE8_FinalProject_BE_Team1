# #312 사건 대표 기사를 언론사 등급, 요약, 발행 순으로 다시 고르기

- 이슈: #312, 담당: 태민, 작성일: 2026-12-23

## 한 줄 요약

같은 사건에 기사가 합류할 때 지금 대표와 비교해 더 나은 기사를 대표로 바꾸고, 3일 정리에서 대표가 지워진 사건은 남은 기사 중에서 다시 고르고 빈 사건은 지운다 (COLLECT-P28, COLLECT-P29).

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 설정 | `teum.news.publisher-grades`: 등급 1~3이 키, 값은 쉼표로 이은 도메인 목록. 없는 도메인은 4등급 |
| 새 클래스 | `PublisherGradeProperties`: `gradeOf(domain)`, `isGraded(domain)`. 같은 도메인이 두 등급에 있으면 시작 실패 |
| 새 에러 | `NEWS_PUBLISHER_GRADE_DUPLICATED_EXCEPTION` (500) |
| 바뀐 것 | `NewsEventService.assign(article, title, summary)`: 합류할 때 지금 대표와 비교 |
| 새 메서드 | `NewsEventService.reselectRepresentatives()`, `deleteEmptyEvents()` |
| 엔티티 | `NewsArticle.promote()`, `demote()`, `NewsEvent.changeRepNouns(repNouns)` |
| 새 쿼리 | `NewsArticleRepository.findRepresentative(event)`, `findAllByEvent(event)`, `NewsEventRepository.findAllWithoutRepresentative()`, `deleteAllEmpty()` |
| 바뀐 것 | `NewsCleanupService.deletePublishedBefore`: news_article 삭제 뒤, article 삭제 전에 재선정과 빈 사건 삭제 |

## 흐름

```
수집 (기사 하나가 한 트랜잭션)
NewsArticleService.register → NewsEventService.assign(article, title, summary)
  → 맞는 사건이 없으면 새 사건의 대표 (#279 그대로)
  → 맞는 사건이 있으면 join
       joinEvent (일단 대표 아님)
       findRepresentative(event)        대표가 둘이면 예외, 그 기사 저장 실패
       대표가 없거나 새 기사가 더 나으면
         옛 대표 demote, 새 기사 promote, rep_nouns를 새 기사 명사로, 로그

3일 정리 (한 트랜잭션, 매일 04:00)
NewsCleanupService.deletePublishedBefore(cutoff)
  → news_tag, article_category, news_article 삭제
  → reselectRepresentatives: 기사는 있는데 대표가 없는 사건마다
       남은 기사 중 가장 나은 기사 promote, rep_nouns를 그 기사 제목 명사로
  → deleteEmptyEvents: 기사가 없는 사건 삭제 (news_article.event_id 외래 키 때문에 이 순서)
  → 뉴스 출처마다 article 삭제
```

## 핵심 메서드

### `NewsEventService`의 `BETTER_FIRST`

- 하는 일: 대표 후보 둘의 우열을 정한다. 앞에 오는 쪽이 더 나은 기사다.
- 왜: 정책 COLLECT-P28의 순서(등급 → 요약 → 먼저 발행 → articleId)를 비교 하나로 둔다. 합류할 때와 3일 정리 두 곳이 같은 규칙을 쓴다 (설계 결정 댓글 7번).

```java
Comparator.comparingInt(RepCandidate::grade)
        .thenComparing(RepCandidate::hasSummary, Comparator.reverseOrder())
        .thenComparing(candidate -> candidate.article().getPublishedAt())
        .thenComparing(candidate -> candidate.article().getArticleId());
```

### `NewsEventService.join(article, summary, nouns, event)`

- 하는 일: 새 기사와 지금 대표 둘만 비교해, 새 기사가 더 나으면 대표를 바꾼다.
- 왜: 대표는 이 규칙으로만 바뀌어 항상 사건 안에서 가장 나은 기사라, 둘만 비교해도 전부 비교한 결과와 같다 (댓글 1번). 지금 대표의 요약은 `ArticleService.findArticleContents`로 읽는다 (댓글 2번).

```java
if (current.isPresent() && !isBetter(article, summary, current.get())) {
    return;
}
current.ifPresent(NewsArticle::demote);
article.promote();
```

### `NewsEventService.reselectRepresentatives()`

- 하는 일: 기사는 남았는데 대표가 없는 사건마다 남은 기사 중 가장 나은 기사를 대표로 올린다.
- 왜: 3일 정리가 대표를 지우면 남은 같은 사건 기사가 목록에 하나도 안 보인다. 같은 트랜잭션에서 고쳐 대표 없는 사건이 보이는 틈이 없다 (댓글 6번).

```java
members.stream()
        .map(member -> toCandidate(member, summaryOf(contents, member)))
        .min(BETTER_FIRST)
        .map(RepCandidate::article)
```

## 헷갈리기 쉬운 것

- **`@ConfigurationProperties`로 쉼표 목록 읽기**: yml의 `1: a.com, b.com`처럼 한 줄 문자열을 `List<String>`에 넣으면 스프링이 쉼표로 나누고 앞뒤 공백을 지운다. 테스트에서 모든 도메인에 공백이 없는지 확인했다.
- **도메인은 정확히 같을 때만**: `it.chosun.com`(1등급), `chosun.com`(2등급), `biz.chosun.com`(3등급)이 따로 맞는다. `www.it.chosun.com`은 4등급이다. 틀려도 4등급으로 떨어질 뿐이고, 등급표에 없는 도메인은 로그로 남겨 12/24에 목록을 바로잡는다 (댓글 4번).
- **record 생성자에서 검증하면 서버 시작이 실패한다**: `PublisherGradeProperties`의 compact 생성자(record의 짧은 생성자)가 중복 도메인에 예외를 던지면 바인딩이 실패해 앱이 뜨지 않는다.
- **대표가 없는 사건에 합류한 기사는 대표가 된다**: `findRepresentative`가 비어 있으면 비교 없이 새 기사를 올린다.
- **rep_nouns는 새 대표 명사로 바뀐다**: 화면 제목과 비교 기준을 맞추지만, 사건 범위가 옮겨 갈 수 있다. 바뀔 때마다 사건 id, 옛/새 대표 articleId, 옛/새 rep_nouns를 로그로 남겨 12/24에 점검한다 (댓글 5번).
- **`deleteAllEmpty`는 JPQL 일괄 삭제**: 실행 전에 하이버네이트가 앞의 promote와 rep_nouns 변경을 먼저 DB에 반영(flush)한다.

## 한계·다음 이슈

- article 행이 없는 news_article은 요약 없음, 제목 없음으로 처리한다 (news_article.article_id에 외래 키 없음). 지금은 3일 정리가 같은 기준으로 둘 다 지워서 생기지 않는다.
- 한 사건에 대표가 둘이면 그 사건에 합류하는 기사 저장이 실패한다. 망가진 데이터를 덮지 않으려는 것이고, 기사 하나가 한 트랜잭션이라 수집은 계속된다.
- 재선정을 3일 정리 밖에서 부르게 되면 캐시 삭제를 같이 챙겨야 한다. 지금 대표가 바뀌는 곳은 수집(`NewsDataCollector` finally가 삭제)과 3일 정리(`NewsCleanupScheduler`가 삭제)뿐이다 (댓글 8번).
- 등급표는 12/24 실제 데이터로 조정한다.
