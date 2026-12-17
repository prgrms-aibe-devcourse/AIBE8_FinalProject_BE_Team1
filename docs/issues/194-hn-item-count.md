# #194 Hacker News 인기글 30개 · 최신글 50개로 늘리고 저장된 글은 상세 요청 건너뛰기

- 이슈: #194 · 담당: 지웅 · 작성일: 2026-12-16

## 한 줄 요약

HN 인기글을 30개, 최신글을 50개로 늘리고, 이미 저장한 글은 상세를 다시 부르지 않게 해서 하루 호출 한도(2100) 안에 들어오게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `HackerNewsCollector` — `TOP_ITEM_COUNT` 10 → 30, `NEW_ITEM_COUNT` 30 → 50. 저장된 번호는 상세를 부르지 않는다 |
| 바뀐 것 | `HnItemService` — `LATEST_ITEM_COUNT` 30 → 50 (최신글 API와 정리 기준이 같이 바뀐다), `findSavedHnIds()` 추가 |
| 바뀐 것 | `HnItemService.createItems(List<HnTopRank>, List<CollectedHnItem>)` — 인기 순위와 새 글을 따로 받는다 |
| 새 dto | `HnTopRank`(hnId, rank) — `RankedHnItem`(rank, 글)을 대신한다. 저장된 글은 글 내용 없이 자리만 넘기기 때문이다 |
| 바뀐 API | `GET /api/public/tech-feeds/hacker-news/latest` — 50개, 인기글 API는 최대 30개 |

## 흐름

```
CollectScheduler(30분마다) → HackerNewsCollector.collect(context)
     ① 인기글 번호 목록 앞 30개 → 이미 저장된 번호를 한 번에 찾는다 (findSavedHnIds)
          - 저장된 글: 상세를 부르지 않고 자리(rank)만 남긴다 → 중복으로 센다
          - 새 글: 상세를 부른다 (job · 지워진 글은 건너뜀, 한도에 걸리면 멈춤)
     ② 인기글 도중 한도에 걸리면 받은 것을 버리고 지난 순위를 그대로 둔다
     ③ 최신글 번호 목록 앞 50개 → ①과 같게. 인기글에서 이미 받은 글은 다시 부르지 않는다
     → HnItemService.createItems(인기 순위, 새 글)
          순위 비우기 → 저장된 글은 순위만 갱신 → 새 글 저장
```

## 핵심 메서드

### `HackerNewsCollector.CollectRun.fetchList()`

- 하는 일: 번호 목록을 받아 저장된 번호를 한 번에 찾고, 새 번호만 상세를 부른다. 남은 글은 목록에서의 원래 자리를 순위로 갖는다.
- 왜: 전에는 수집할 때마다 모든 글의 상세를 불러서, 개수를 늘리면 한 번에 최대 82번, 하루 3936번으로 한도를 넘는다. HN 글의 제목 · 링크 · 올린 시각은 저장한 뒤 바뀌지 않아서 다시 부를 필요가 없다.

```java
Set<Long> savedHnIds = hnItemService.findSavedHnIds(hnIds);
for (int index = 0; index < hnIds.size(); index++) {
    boolean kept = isKept(hnIds.get(index), savedHnIds); // 저장된 글은 상세 요청 없이 true
    if (quotaExhausted) break;
    if (kept) topRanks.add(new HnTopRank(hnIds.get(index), index + 1));
}
```

### `HnItemService.createItems()`

- 하는 일: 인기 순위를 비우고, 저장된 글은 순위만 바꾸고, 새 글을 순위와 함께 저장한다.
- 왜: 저장된 글은 상세를 받지 않아서 글 내용이 없다. 그래서 순위(`HnTopRank`)와 새 글(`CollectedHnItem`)을 따로 받는다.

## 한계·다음 이슈

- 이미 저장한 글이 HN에서 나중에 지워지거나(dead · deleted) 제목이 바뀌어도 반영되지 않는다. 그런 글은 화면에서 빠지면 정리(#109)로 지워진다.
- 저장하지 않는 글(job, 지워진 글)은 저장되지 않으므로 목록에 남아 있는 동안 수집마다 상세를 다시 부른다. 실제 수집에서 한 번에 1개 정도였다.
- 노션 테크 피드 정책의 인기글 · 최신글 개수와 정리 기준(최신 30개 → 50개)을 고쳐야 한다.
- 다음 이슈: HN 글 키워드 태그 저장.
