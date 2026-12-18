# #222 NewsData 수집기가 기사를 저장하고 뉴스 기사로 등록

- 이슈: #222, 담당: 태민, 작성일: 2026-12-18

## 한 줄 요약

NewsData 수집기가 거르기를 통과한 기사마다 article 저장과 news_article 등록을 한 트랜잭션으로 하고, 저장, 중복, 건너뜀 수를 `CollectResult`에 담는다. 이미 저장된 기사를 만나면 그 페이지까지만 처리하고 카테고리를 멈춘다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `NewsDataArticleSaver` — `save(sourceId, article)`: article 저장(`ArticleService.saveIfAbsent`)과 뉴스 기사 등록(`NewsArticleService.createNewsDataArticle`)을 한 트랜잭션으로 |
| 바뀐 것 | `NewsDataCollector.collectCategory` — 기사마다 저장하고 결과를 셈. 이미 저장된 기사를 만난 페이지 뒤에 `REACHED_SAVED`로 멈춤 |
| 바뀐 것 | `NewsDataCollector.collect` — try-finally로 감싸고 finally에서 `newsListCache.evict(Block.NEWS)` |
| 바뀐 것 | `NewsDataSkipReason` — `ALREADY_SAVED`(중복), `INVALID_ARTICLE`(건너뜀) 추가 |
| 바뀐 것 | `NewsDataStopReason` — `REACHED_SAVED`(카테고리만 멈춤) 추가 |
| 바뀐 것 | `NewsDataCategoryResult`에 `saved` 추가. `CollectResult`의 저장 수가 이제 0이 아님 |
| 바뀐 것 | `NewsMapper.toArticleSaveRequest(sourceId, article)` — guid=id, summary=metaDescription, link=url, 발행 시각은 서울 시간 |

## 흐름

```
수집 스케줄러 → NewsDataCollector.collect(context)
  try
    → 카테고리마다 collectCategory()
         페이지 요청 → 기사마다
           ① 정제(cleaner) → 거르기(filter). 걸리면 이유별로 세고 다음 기사
           ② articleSaver.save(sourceId, article)   ← 기사마다 트랜잭션 하나
                true  → saved++
                false → ALREADY_SAVED(중복), 이 페이지 뒤 멈춤 표시
                DataIntegrityViolationException
                    guid 충돌이면 ALREADY_SAVED + 멈춤 표시, 아니면 그대로 던짐 → 회차 실패
                BusinessException → 경고 로그, INVALID_ARTICLE(건너뜀), 다음 기사
                그 밖의 예외 → 잡지 않음 → 회차 실패
         페이지를 다 돌고 멈춤 표시가 있으면 REACHED_SAVED로 그 카테고리만 끝
         (다음 카테고리는 계속 받음)
    → 마지막 카테고리가 ACCESS_DENIED면 NEWSDATA_UNAUTHORIZED_EXCEPTION
    → CollectResult(saved, duplicate, skipped)
  finally
    → newsListCache.evict(Block.NEWS)   성공이든 실패든 한 번
```

### 기사를 저장하지 않는 경우

| 단계 | 상황 | 이유 | 집계 |
| --- | --- | --- | --- |
| 거르기 | 요약이 없거나 태그뿐 | `NO_SUMMARY` | 건너뜀 |
| 거르기 | 링크가 없거나 깨짐 | `INVALID_LINK` | 건너뜀 |
| 거르기 | 발행 시각이 UTC 형식이 아님 | `INVALID_PUBLISHED_AT` | 건너뜀 |
| 거르기 | RSS로 받는 언론사(이투데이 등) 기사 | `RSS_SOURCE_DOMAIN` | 중복 |
| 저장 | 같은 출처에 이미 저장된 guid | `ALREADY_SAVED` + 그 페이지 뒤 멈춤 | 중복 |
| 저장 | 동시 저장으로 guid 유니크 충돌 | `ALREADY_SAVED` + 그 페이지 뒤 멈춤 | 중복 |
| 저장 | `BusinessException`(입력값, 링크, 발행 시각) | `INVALID_ARTICLE` | 건너뜀 |
| 저장 | 그 밖의 오류(DB 연결, 다른 제약 충돌 등) | 잡지 않음 → 회차 실패 | 없음 |

## 핵심 메서드

### `NewsDataArticleSaver.save()`

- 하는 일: article을 저장하고, 새로 저장됐으면 뉴스 기사로 등록한다. 둘 중 하나라도 실패하면 둘 다 롤백된다.
- 왜: 수집기가 두 서비스를 따로 부르면 article만 남고 등록이 실패할 수 있다. 그러면 다음 회차에 "이미 저장됨"으로 건너뛰어 목록에 영영 안 나오는 글이 생긴다 (#222 설계 결정 1).
- 안에서 예외를 잡지 않는다. 잡으면 롤백 전용(rollback-only, 커밋할 수 없다고 표시된)으로 바뀐 트랜잭션을 커밋하려다 `UnexpectedRollbackException`이 난다. 그래서 충돌과 오류는 트랜잭션이 끝난 뒤 수집기에서 나눈다.

```java
Optional<Long> articleId = articleService.saveIfAbsent(newsMapper.toArticleSaveRequest(sourceId, article));
if (articleId.isEmpty()) {
    return false;
}
newsArticleService.createNewsDataArticle(newsMapper.toNewsDataNewsItem(articleId.get(), article));
```

### `NewsDataCollector.collectCategory()`의 멈춤

- 하는 일: 이미 저장된 기사를 만나도 그 페이지의 나머지 기사는 처리하고, 다음 페이지는 요청하지 않는다.
- 왜: NewsData는 최신순이라 저장된 기사 뒤는 이미 받은 기사일 가능성이 높다. 다음 페이지를 요청하지 않아 크레딧을 아낀다. 같은 페이지의 나머지는 처리해 새 기사를 놓치지 않는다 (#222 설계 결정 3, COLLECT-P13).

```java
if (reachedSaved) {
    return result(category, budget, fetched, saved, NewsDataStopReason.REACHED_SAVED, skipped);
}
```

### `NewsDataCollector.collect()`의 캐시 삭제

- 하는 일: 수집이 끝나면 성공이든 실패든 뉴스 블록 캐시 6개를 한 번 지운다.
- 왜: 기사마다 커밋되므로 중간에 접근 거부나 DB 오류로 회차가 실패해도 앞에서 저장한 기사는 DB에 남는다. 처음 결정(저장 1건 이상일 때만)은 실패 경로에서 캐시를 지우지 못해서 바꿨다. NewsData는 하루 두 번이라 저장 0건일 때 지우는 비용은 무시할 만하다 (#222 설계 결정 변경 댓글).
- `evict`는 Redis 예외를 안에서 잡아 로그만 남긴다. 그래서 finally가 원래 예외를 가리지 않는다.

```java
try {
    ...
    return toCollectResult(results);
} finally {
    newsListCache.evict(Block.NEWS);
}
```

## 한계·다음 이슈

- 링크로 출처 간 중복을 거르는 것과 추적 파라미터(`utm_*`) 제거는 다음 이슈에서 한다.
- 요청 기간은 아직 `fetchWindow.fromDate(Optional.empty())`라 "지금 - 24시간"으로 고정이다. 마지막 성공 시각으로 정하는 건 현정님 메서드가 생긴 뒤에 한다.
- 실제 NewsData.io 호출로는 확인하지 않았다 (크레딧, 출처 꺼짐). 테스트로만 확인했고, 실제 수집은 출처를 켠 뒤 확인한다.
