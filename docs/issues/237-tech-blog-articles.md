# #237 기술 블로그 회사 글 목록 커서 조회 API

- 이슈: #237 · 담당: 현정 · 작성일: 2026-12-19

## 한 줄 요약

`GET /api/public/tech-blogs/{sourceId}/articles`로 기술 블로그 회사 하나의 글을 최신순으로 20개씩 준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/tech-blogs/{sourceId}/articles?cursor=` |
| TechBlogService | 출처를 확인하고 #205 `findLatestArticles()`로 글을 읽는다. |
| TechBlogMapper | 글과 출처 이름을 응답 모양으로 바꾼다. |
| TechBlogArticleResponse | `id · title · content · link · source · date` |
| SourceService | `findEnabledSource()`로 켜져 있고 종류가 맞는 출처를 찾는다. |
| SourceInfo | `name`을 더했다. |
| ErrorCode | `TECH_BLOG_NOT_FOUND_EXCEPTION`(404)을 더했다. |
| 테스트 | `TechBlogControllerTest` |

## 흐름

```text
GET /api/public/tech-blogs/{sourceId}/articles?cursor=
  → TechBlogController.getArticles()
  → TechBlogService.getArticles(sourceId, cursor)
       ① SourceService.findEnabledSource(sourceId, TECH_BLOG)
          └─ 없음 → TECH_BLOG_NOT_FOUND_EXCEPTION(404)
       ② ArticleService.findLatestArticles(sourceId, null, cursor, 20)
          └─ 커서를 풀 수 없음 → ARTICLE_INVALID_CURSOR_EXCEPTION(400)
       ③ 글마다 TechBlogMapper.toArticleResponse(글, 출처 이름)
  → CursorResponse<TechBlogArticleResponse>
```

## 핵심 결정

### 출처 확인은 collect의 SourceService에 둔다

blog는 엔티티가 없고 다른 도메인 데이터는 그 도메인 Service로만 읽는다.
그래서 `SourceService.findEnabledSource(sourceId, domain)`를 더했다.
없는 출처와 꺼진 출처와 종류가 다른 출처를 쿼리 하나로 거르고 `Optional`로 돌려준다.
blog는 비어 있으면 `TECH_BLOG_NOT_FOUND_EXCEPTION`을 던진다.

### 기준 시각은 넘기지 않는다

기술 블로그 글은 지우지 않으므로 `baseline`에 null을 넘겨서 모든 글을 읽는다.

### 커서 오류는 공통 에러 코드를 그대로 쓴다

커서를 푸는 일은 #205 `findLatestArticles()`가 한다.
그래서 틀린 커서는 `ARTICLE_INVALID_CURSOR_EXCEPTION`(400)이 그대로 나간다.

## 다른 사람이 쓰는 법

- 프런트는 첫 페이지에 `cursor`를 비우고 다음 페이지에 앞 응답의 `nextCursor`를 넣는다.
- `hasNext`가 false면 마지막 페이지다.
- `SourceService.findEnabledSource(sourceId, domain)`는 다른 종류 출처에도 쓸 수 있다.

## 헷갈리기 쉬운 것

- 응답의 `content`는 글의 `summary`이고 `date`는 `publishedAt`이다. 뉴스 응답과 칸 이름을 맞췄다.
- MapStruct 매퍼에 인자를 두 개 넘기면 `source = "article.summary"`처럼 인자 이름을 앞에 붙여서 어느 인자의 값인지 적는다.

## 한계·다음 이슈

- 모든 페이지를 DB에서 읽는다. 첫 페이지 캐시는 나중에 성능 개선으로 한다.
- 회사 파일 목록 API(BLOG-01)는 #236에서 한다.

## 확인 결과

`./gradlew build`를 실행해 전체 테스트 682개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 없는 출처 · 뉴스 출처 · 꺼진 기술 블로그 | 테스트 | 404 · `TECH_BLOG_NOT_FOUND_EXCEPTION` |
| 틀린 커서 | 테스트 | 400 · `ARTICLE_INVALID_CURSOR_EXCEPTION` |
| 응답 칸 | 테스트 | `content`에 요약 · `source`에 출처 이름 · `date`에 발행 시각 |
| 토스 글 21개 | `bootRun` 뒤 curl로 `/913/articles` 호출하고 `nextCursor`로 다시 호출 | 1페이지 20개(`hasNext` true) · 2페이지 1개(`hasNext` false) |
| 뉴스 출처 907 · 없는 출처 999999 | curl | 404 · `TECH_BLOG_NOT_FOUND_EXCEPTION` |
| 틀린 커서 | curl | 400 · `ARTICLE_INVALID_CURSOR_EXCEPTION` |
