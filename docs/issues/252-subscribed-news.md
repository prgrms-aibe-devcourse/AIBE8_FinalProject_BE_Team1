# #252 구독한 키워드가 붙은 기사 목록 API (KEYWORD-05)

- 이슈: #252, 담당: 태민, 작성일: 2026-12-21

## 한 줄 요약

로그인 사용자가 구독한 키워드가 붙은 대표 기사를 실시간과 뉴스 블록 구분 없이 발행 시각 최신순으로 20개씩 주는 `GET /api/news/subscriptions`를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/news/subscriptions?cursor=`: 구독한 키워드가 붙은 기사 목록. 로그인 필요, 응답은 `CursorResponse<NewsResponse>` |
| 바뀐 것 | `NewsController`: 클래스 경로를 `/api`로 바꾸고 메서드마다 `/public/news`, `/public/news/categories`, `/news/subscriptions`를 붙임. 기존 주소는 그대로 |
| 새 메서드 | `NewsListService.getSubscribedNews(memberId, cursor)` |
| 새 메서드 | `SubscriptionService.findSubscribedKeywordIds(memberId)`: 기존 `findAllByMemberIdOrderByIdAsc` 재사용 |
| 새 쿼리 | `NewsArticleRepository.findSubscribed`: 대표 기사 + `NewsTag` EXISTS(`keywordId IN`) + 커서. 블록, 기준선, 카테고리 조건 없음 |
| 리팩토링 | `NewsListService.toCursorResponse(rows, nextCursorOf)`: "21개 조회 → 다음 페이지 판단 → 20개 자르기 → 다음 커서"를 두 목록이 같이 씀 |

## 흐름

```
GET /api/news/subscriptions?cursor=...
  → SecurityConfig: /api/** 는 로그인 필요 (토큰이 없으면 401 UNAUTHORIZED_EXCEPTION)
  → NewsController.getSubscribedNews(loginMember, cursor)
  → NewsListService.getSubscribedNews(memberId, cursor)
       ① SubscriptionService.findSubscribedKeywordIds(memberId)
       ② 비어 있으면 DB 조회 없이 CursorResponse.empty()
       ③ NewsCursor.decode(cursor) (비어 있으면 첫 페이지, 해석할 수 없으면 400 NEWS_INVALID_CURSOR_EXCEPTION)
       ④ NewsArticleRepository.findSubscribed(keywordIds, publishedAt, articleId, 21개)
       ⑤ toCursorResponse(rows, 구간 0으로 다음 커서 만들기)
  → 200 { items, nextCursor, hasNext }
```

## 핵심 메서드

### `NewsArticleRepository.findSubscribed`

- 하는 일: 구독한 키워드 중 하나라도 붙은 대표 기사를 커서 뒤에서 최신순으로 찾는다.
- 왜: `JOIN NewsTag` + `DISTINCT`는 생긴 중복을 나중에 지우고, 커서 정렬과 함께 쓰면 쿼리가 복잡해진다. EXISTS는 처음부터 중복이 생기지 않고, 카테고리 조건(`ArticleCategory` EXISTS)과 모양이 같다. `news_tag (keyword_id, article_id)` 유니크 인덱스를 쓴다.

```java
WHERE na.isRepresentative = true
AND EXISTS (
    SELECT 1 FROM NewsTag nt
    WHERE nt.article = na AND nt.keywordId IN :keywordIds)
AND (na.publishedAt < :publishedAt OR (na.publishedAt = :publishedAt AND na.articleId < :articleId))
```

### `NewsListService.getSubscribedNews`

- 하는 일: 구독 키워드 id를 키워드 도메인에서 받아 기사 목록을 만든다.
- 왜: 다른 도메인 데이터는 그 도메인 Service로만 조회한다는 팀 규칙 때문이다. 구독을 쿼리에서 직접 조인하면 쿼리는 한 번이지만, 구독 테이블이 바뀔 때 뉴스 쿼리가 깨진다. 구독은 최대 10행이라 쿼리가 한 번 늘어나는 비용은 작다.

```java
List<Long> keywordIds = subscriptionService.findSubscribedKeywordIds(memberId);
if (keywordIds.isEmpty()) {
    return CursorResponse.empty();
}
```

## 다른 사람이 쓰는 법

- 프론트는 `GET /api/news/subscriptions`에 Authorization 헤더를 붙여 부른다. 첫 페이지는 cursor를 비우고, 다음 페이지는 응답의 `nextCursor`를 넘긴다.
- 기존 `/api/public/news`, `/api/public/news/categories` 주소와 응답은 그대로다.

## 헷갈리기 쉬운 것

- **주소를 `/api/public` 아래에 두면 안 되는 이유**: `/api/public/**`는 `permitAll`(로그인 없이 통과)이다. 그 아래에 두면 비로그인 요청도 컨트롤러까지 들어오고, `@AuthenticationPrincipal LoginMember`가 null이라 `loginMember.memberId()`에서 401이 아니라 500이 난다. `/api/**`는 기본이 로그인 필요라 설정을 바꾸지 않아도 401을 준다.
- **`toCursorResponse`에 다음 커서를 함수로 넘기는 이유**: 두 목록은 다음 커서의 구간 값만 다르다(카테고리 실시간 블록은 출처별 구간, 구독 목록은 0). 값을 미리 만들어 넘기면 다음 페이지가 없을 때도 만들어야 한다. `Function<NewsListRow, String>`으로 넘기면 다음 페이지가 있을 때만 마지막 행으로 만든다.
- **IN에 빈 리스트가 가지 않게 먼저 돌려보내는 이유**: `IN ()`은 DB에 따라 문법 오류가 나거나 처리가 달라진다. 구독이 없으면 결과가 빈 목록인 것이 확실하므로 쿼리를 보내지 않고 `CursorResponse.empty()`를 준다.
- **대표 기사에 태그가 없으면 안 보이는 동작 (KEYWORD-P08)**: 조건이 "대표 기사에 붙은 태그"라서, 같은 사건의 다른 기사에만 키워드가 걸려 있으면 그 사건은 안 보인다. 정책에서 받아들인 동작이다. 사건 묶기 전에는 모든 기사가 대표라 일어나지 않는다.

## 한계·다음 이슈

- 목록 인덱스 `idx_news_article_list`가 `block`으로 시작해서 블록 구분이 없는 이 정렬에는 쓰이지 않는다. 드문 키워드만 구독하면 20개를 찾을 때까지 오래 훑는다. 보관 기간이 3일이라 몇천 건 수준이어서 인덱스는 추가하지 않고 부하 테스트에서 확인한다.
- 쿼리가 2번(구독 조회 + 기사 조회)이다. 서비스가 커져 쿼리 횟수가 문제가 되면 구독을 직접 조인하는 B안을 다시 검토한다.
- 스크롤 도중 구독을 바꾸면 다음 페이지부터 새 구독 기준으로 나온다. 커서가 "이 시각, id보다 오래된 것"이라 이미 본 기사가 다시 나오거나 빠지지는 않는다.
