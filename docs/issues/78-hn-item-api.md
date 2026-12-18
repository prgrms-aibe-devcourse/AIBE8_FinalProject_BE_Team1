# #78 Hacker News 인기글·최신글 조회 API

- 이슈: #78 · 담당: 지웅 · 작성일: 2026-12-08

## 한 줄 요약

테크 피드 화면의 Hacker News 두 블록에 보여 줄 인기글·최신글 조회 API를 만들었다. 로그인 없이 호출할 수 있다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/hn-items/top` — topRank가 있는 글을 순위순(1위부터)으로 |
| API | `GET /api/public/hn-items/latest` — postedAt 최신순 30개 |
| 새 클래스 | `HnItemController`, `HnItemMapper`, `dto/HnItemResponse`(hnId, title, link, discussionLink, postedAt, topRank) |
| 새 인터페이스 | `HnItemApi` — Swagger 문서(`@Operation`, `@SecurityRequirements`)만 모아 둔 인터페이스. `HnItemController`가 구현한다 |
| 바뀐 것 | `HnItemService` — `getTopItems()`, `getLatestItems()` 추가 |
| 바뀐 것 | `HnItemRepository` — 조회 메서드 두 개 추가 |
| 바뀐 것 | `HnItem` — `top_rank`, `posted_at` 인덱스 추가 |
| 테스트 | `HnItemControllerTest` — 4개 |

## 흐름

```
GET /api/public/hn-items/top → HnItemController.getTopItems()
  → HnItemService.getTopItems()
      ① topRank가 있는 글만, topRank 오름차순으로 조회
      ② HnItemMapper.toResponse()로 응답 DTO로 바꾼다
  → 200 + 목록 (인기글이 없으면 빈 배열)

GET /api/public/hn-items/latest → HnItemController.getLatestItems()
  → HnItemService.getLatestItems()
      ① postedAt 내림차순으로 30개만 조회
      ② HnItemMapper.toResponse()
  → 200 + 목록
```

- `/api/public/**`라서 토큰 없이 호출된다. SecurityConfig는 고치지 않았다.
- 같은 글이 인기글이면서 최신 30개 안에 있으면 두 응답에 모두 나온다 (#66 설계).
- 실패 경우는 없다. 조회할 글이 없으면 빈 배열을 돌려준다.

## 핵심 메서드

### `HnItemService.getLatestItems()`

- 하는 일: 최신 글 30개를 응답 DTO로 돌려준다.
- 왜 `Limit`로 넘기나: `findTop30By...`처럼 숫자를 메서드 이름에 넣지 않고, 개수를 이름 있는 상수로 서비스 한 곳에 두기 위해서다.

```java
private static final int LATEST_ITEM_COUNT = 30;

return hnItemRepository.findAllByOrderByPostedAtDesc(Limit.of(LATEST_ITEM_COUNT)).stream()
        .map(hnItemMapper::toResponse)
        .toList();
```

### `HnItemService.getTopItems()`

- 하는 일: topRank가 있는 글만 순위순으로 돌려준다.
- 왜 개수 제한이 없나: 순위는 수집할 때 인기글 10개에만 들어간다(#66). 그래서 조회 쪽에서 다시 자르지 않는다.

```java
return hnItemRepository.findAllByTopRankIsNotNullOrderByTopRankAsc().stream()
        .map(hnItemMapper::toResponse)
        .toList();
```

### `HnItem`의 `@Table(indexes = ...)`

- 하는 일: 두 조회가 쓰는 컬럼에 인덱스를 건다.
- 왜: 인기글은 `top_rank`로 거르고 정렬한다. 최신글은 `posted_at`으로 정렬한다. 인덱스가 없으면 글이 쌓일수록 테이블 전체를 읽는다.

```java
@Table(indexes = {
    @Index(name = "idx_hn_item_top_rank", columnList = "top_rank"),
    @Index(name = "idx_hn_item_posted_at", columnList = "posted_at")
})
```

## 다른 사람이 쓰는 법

- 프론트: 테크 피드 화면의 두 블록이 각각 `/top`, `/latest`를 부른다. 응답은 배열 그대로다 (`CursorResponse`를 쓰지 않는다. 개수가 고정이라 다음 페이지가 없다).

## 헷갈리기 쉬운 것

- **Swagger 문서 인터페이스 분리**(이 저장소에서 처음 씀): 리뷰 제안으로 문서 어노테이션을 `HnItemApi`로 옮겼다. springdoc(Swagger 문서를 만드는 라이브러리)은 컨트롤러가 구현한 인터페이스의 어노테이션도 읽는다. 경로(`@GetMapping`)는 컨트롤러에 그대로 둔다. 다른 컨트롤러(`AuthController`, `MemberController`)는 아직 컨트롤러 안에 문서를 둔다.

- **`Limit`**(이 저장소에서 처음 씀): Spring Data의 개수 제한 인자다. `Limit.of(30)`을 넘기면 쿼리에 `limit 30`이 붙는다. 페이지 번호가 필요 없을 때 `Pageable` 대신 쓴다.
- **`@Index`**(이 저장소에서 처음 씀): `columnList`에는 자바 필드 이름(`topRank`)이 아니라 DB 컬럼 이름(`top_rank`)을 쓴다.

## 한계·다음 이슈

- 운영 DB는 `ddl-auto: validate`라 인덱스가 자동으로 생기지 않는다. 운영에 반영할 때 `CREATE INDEX` SQL이 필요하다.
- 실제 서버에서는 글 3개로만 확인했다. 30개 제한은 테스트로 확인했다.
- Swagger UI 화면은 열어 보지 않았다.
- 다음 이슈: HN 수집기(#63의 ApiCollector 구현), 화면에서 빠진 글 정리(COLLECT-14, POL-FEED-16). 정리는 #109에서 했다.
