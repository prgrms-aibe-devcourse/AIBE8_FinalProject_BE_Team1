# #109 Hacker News 화면에서 빠진 글 하루 한 번 정리

- 이슈: #109 · 담당: 지웅 · 작성일: 2026-12-09

## 한 줄 요약

매일 새벽 4시에, 인기 순위에도 최신 30개에도 없어 화면에 다시 나오지 않는 HN 글을 지운다. (테크 피드 정책 POL-FEED-16)

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `HnItemCleanupScheduler` — 매일 04:00에 정리를 실행하고 지운 수를 로그로 남긴다 |
| 바뀐 것 | `HnItemService.deleteHiddenItems()` — 최신 30개를 남기고 순위 없는 글을 지운 뒤 지운 수를 돌려준다 |
| 바뀐 것 | `HnItemRepository.deleteAllByTopRankIsNullAndIdNotIn()` — 지우는 DELETE 한 번 |
| 바뀐 것 | `docs/issues/66-hn-item.md`, `78-hn-item-api.md` — "3일 지난 글 정리"를 정책 기준 문장으로 고침 |

## 흐름

```
매일 04:00 → HnItemCleanupScheduler.deleteHiddenItems()
           → HnItemService.deleteHiddenItems()
                ① 최신 30개의 id를 구한다 (조회 API와 같은 메서드·상수)
                ② 비어 있으면 저장된 글이 없다는 뜻 → 0
                ③ 순위가 없고 ①에 없는 글을 DELETE 한 번으로 지운다
           → "화면에서 빠진 Hacker News 글 N개를 지웠다" (info 로그)
```

## 핵심 메서드

### `HnItemService.deleteHiddenItems()`

- 하는 일: 남길 글(최신 30개)의 id를 구해 넘기고, 지운 수를 돌려준다.
- 왜: JPQL에는 `LIMIT`이 없고 MySQL은 `IN` 서브쿼리 안의 `LIMIT`을 지원하지 않는다. 그래서 30개는 서비스에서 구한다. 조회 API(`getLatestItems`)와 같은 메서드·같은 상수를 써서 화면에 보이는 30개와 남기는 30개가 항상 같다.

```java
List<Long> latestIds = hnItemRepository.findAllByOrderByPostedAtDesc(Limit.of(LATEST_ITEM_COUNT)).stream()
        .map(HnItem::getId)
        .toList();
if (latestIds.isEmpty()) {
    return 0;
}
return hnItemRepository.deleteAllByTopRankIsNullAndIdNotIn(latestIds);
```

### `HnItemRepository.deleteAllByTopRankIsNullAndIdNotIn()`

- 하는 일: 순위가 없고 남길 목록에 없는 글을 DELETE 한 번으로 지운다.
- 왜: 글을 하나씩 불러와 지우면 글 수만큼 SQL이 나간다. `hn_item`은 다른 테이블이 참조하지 않고 엔티티 콜백도 없어서 벌크 DELETE(엔티티를 거치지 않고 SQL 한 번으로 여러 줄을 지우는 것)로 충분하다.

```java
@Modifying(flushAutomatically = true, clearAutomatically = true)
@Query("delete from HnItem h where h.topRank is null and h.id not in :keepIds")
int deleteAllByTopRankIsNullAndIdNotIn(Collection<Long> keepIds);
```

## 헷갈리기 쉬운 것

- **빈 `not in ()`**: 빈 목록을 넘기면 SQL 문법 오류가 나거나, 뜻으로는 "모든 글"이 대상이 된다. 그래서 최신 목록이 비면 쿼리를 보내지 않는다.
- **테스트의 `deleteAllInBatch()`**: 테스트는 로컬 MySQL을 그대로 쓴다. 이미 있던 글이 "최신 30개"를 차지하지 않게 표를 비우고 시작한다. 클래스의 `@Transactional`로 테스트가 끝나면 롤백된다.

## 한계·다음 이슈

- 새벽 4시에 실제로 실행되는 것은 확인하지 못했다. 테스트로 서비스 메서드를, SQL 로그로 DELETE 한 번을 확인했다.
- 회원 정리와 같은 4시라 기본 스케줄러 스레드(1개)에서 차례로 돈다.
- 다음 이슈: HN 조회 API 주소를 명세(`/api/public/tech-feeds/hacker-news/top`, `/latest`)대로 바꾸기.
