# #66 Hacker News 글 저장(hn_item)과 중복 건너뛰기

- 이슈: #66 · 담당: 지웅 · 작성일: 2026-12-07

## 한 줄 요약

수집기가 넘겨준 Hacker News 인기글·최신글을 `hn_item`에 저장하는 메서드를 만들었다. 이미 있는 글은 새로 저장하지 않고 인기 순위만 바꾼다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 엔티티 | `HnItem` — hnId(유니크), title, link, discussionLink, postedAt, topRank(인기 순위, 인기글이 아니면 null) |
| 리포지토리 | `HnItemRepository` — hnId 여러 개로 한 번에 조회, 모든 글의 순위를 한 번에 비우기 |
| 서비스 | `HnItemService.createItems()` — 인기글·최신글 목록 저장, 저장 건수·중복 건수 반환 |
| DTO | `CollectedHnItem`(수집기가 넘겨 주는 글), `HnItemSaveResult`(저장 건수, 중복 건수) |
| 테스트 | `HnItemServiceTest` — 9개 |

## 흐름

API는 없다. 다음 이슈의 수집기가 HN에서 글을 받아 이 메서드를 부른다.

```
수집기 → HnItemService.createItems(topItems, newItems)
          ① 인기글 목록이 비어 있지 않으면 모든 글의 topRank를 null로 (UPDATE 한 번)
             비어 있으면 건너뜀 → 지난 순위가 그대로 남는다
          ② 인기글 목록 순서대로 1위부터 순위를 붙인다
          ③ 두 목록을 hnId로 합친다 (두 목록에 다 있는 글은 하나로)
          ④ 이미 저장된 글을 IN 조회 한 번으로 가져와 인기글이면 순위만 넣는다
          ⑤ 나머지 새 글만 saveAll
       → HnItemSaveResult(새로 저장한 수, 받은 수 - 새로 저장한 수)

같은 hnId가 동시에 두 번 저장되면 → hn_id UNIQUE 위반, DataIntegrityViolationException
```

인기글 블록은 topRank가 있는 글을 순위순으로, 최신글 블록은 postedAt 최신순 30개를 보여 준다 (조회 API는 다음 이슈). 그래서 두 목록에 다 있는 글은 두 블록에 모두 보인다.

## 핵심 메서드

### `HnItemService.createItems()`

- 하는 일: 이번 수집의 인기 순위로 모두 바꾸고, 새 글만 저장한다.
- 왜 순위를 먼저 전부 비우나: 순위에서 빠진 글을 하나씩 찾지 않아도 되고, DB의 순위가 항상 이번 수집 결과와 같아진다.
- 왜 빈 인기글 목록이면 건너뛰나: 인기글 요청만 실패해 빈 목록이 오면 인기글 블록이 통째로 비기 때문이다.

```java
if (!topItems.isEmpty()) {
    hnItemRepository.updateAllTopRanksToNull(LocalDateTime.now());
}
Map<Long, Integer> topRanksByHnId = rankByHnId(topItems);
Map<Long, CollectedHnItem> itemsByHnId = mergeByHnId(topItems, newItems);
```

- 중복 건수 = 받은 수 − 새로 저장한 수. 두 수를 더하면 받은 글 수가 되어 collect_log의 saved_count·duplicate_count에 그대로 쓸 수 있다. 두 목록에 모두 있는 글은 한 번은 저장, 한 번은 중복으로 센다.

### `HnItemRepository.updateAllTopRanksToNull()`

- 하는 일: topRank가 있는 모든 글을 UPDATE 한 번으로 null로 바꾼다.
- 왜: 글마다 불러와 바꾸면 쿼리가 글 수만큼 나간다.

```java
@Modifying(flushAutomatically = true, clearAutomatically = true)
@Query("update HnItem h set h.topRank = null, h.updatedAt = :now where h.topRank is not null")
int updateAllTopRanksToNull(LocalDateTime now);
```

### `HnItem` 생성자

- 하는 일: discussionLink(`https://news.ycombinator.com/item?id=` + hnId)를 만들고, 원문 url이 없으면 link에 토론 링크를 넣는다.
- 왜: Ask HN처럼 원문이 없는 글은 HN이 url을 주지 않는다. 화면에서 link를 누르면 항상 어딘가로 가야 한다.

```java
this.discussionLink = DISCUSSION_URL_PREFIX + hnId;
this.link = link == null || link.isBlank() ? discussionLink : link;
```

## 다른 사람이 쓰는 법

- `createItems(topItems, newItems)`: 인기글은 `RankedHnItem`(순위, 글)으로 넘기고, 받은 순위를 그대로 저장한다. (#102에서 바뀜. 처음에는 목록 순서가 곧 순위였다) 10개로 자르는 일은 수집기가 한다.
- 반환값 `HnItemSaveResult`의 두 수를 collect_log에 그대로 넣는다.

## 헷갈리기 쉬운 것

- **`@Modifying` + `@Query` UPDATE**(이 저장소에서 처음 씀): 엔티티를 불러오지 않고 DB에 바로 UPDATE를 보낸다. 그래서 BaseEntity의 `@PreUpdate`가 돌지 않아 `updatedAt`을 쿼리에 직접 넣었다.
- **`flushAutomatically`·`clearAutomatically`**: UPDATE 전에 아직 DB에 안 보낸 변경을 먼저 보내고(flush), UPDATE 뒤에는 메모리에 들고 있던 엔티티를 비운다(clear). 비우지 않으면 뒤이어 조회한 엔티티가 UPDATE 전 순위를 들고 있을 수 있다.

## 한계·다음 이슈

- HN API 호출과 수집기: #63의 ApiCollector를 구현해 붙인다. 인기글 10개 자르기도 여기서 한다.
- 인기글·최신글 조회 API와 `top_rank`·`posted_at` 인덱스: 조회 API 이슈에서 만든다.
- 화면에서 빠진 글 정리(COLLECT-14): 인기 순위에도 최신 30개에도 없는 글을 하루 한 번 지운다(POL-FEED-16). #109에서 했다.
- 컬럼 길이(title 255, link 1000, discussion_link 100)는 ERD와 대조하지 못했다.
