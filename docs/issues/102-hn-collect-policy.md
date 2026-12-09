# #102 Hacker News 수집을 테크 피드 정책에 맞추기

- 이슈: #102 · 담당: 지웅 · 작성일: 2026-12-09

## 한 줄 요약

HN 수집기(#85)가 테크 피드 정책의 「예외와 경계값」과 다르게 동작하던 두 곳을 고쳤다. 글 하나의 상세 요청이 실패해도 수집 전체가 실패하지 않고, 저장하지 않는 글이 있어도 뒤 글의 순위가 당겨지지 않는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 DTO | `dto/RankedHnItem(rank, item)` — HN 목록에서의 원래 자리(1부터)와 글 |
| 바뀐 것 | `HackerNewsCollector` — 글 하나의 상세 요청 실패는 그 글만 건너뜀, 인기글에 원래 자리를 rank로 붙여 넘김 |
| 바뀐 것 | `HnItemService.createItems(List<RankedHnItem>, List<CollectedHnItem>)` — 목록 순서가 아니라 받은 rank로 순위를 저장 |
| 테스트 | `HackerNewsCollectorTest` 2개 추가(8개), `HnItemServiceTest` 1개 추가(10개) |
| 문서 | `85-hacker-news-collector.md` 출처 등록 SQL을 30분 주기(POL-FEED-03)로, `66-hn-item.md`의 `createItems` 사용법 수정 |

## 흐름

```
HackerNewsCollector.collect(context)
  ① topstories.json 번호 목록 → 앞 10개
       실패하면 → BusinessException(HN_API_CALL_FAILED_EXCEPTION) → 수집 실패 (지금처럼)
  ② 자리(1~10)마다 item/{id}.json
       - 상세 요청이 실패 → 그 글만 건너뜀(skipped +1), 다른 글은 계속   ← 바뀜
       - 삭제·dead·job·없는 글 → 건너뜀(skipped +1)
       - 남은 글은 RankedHnItem(원래 자리, 글)로 담는다                    ← 바뀜
  ③ newstories.json 앞 30개 → ②와 같이 받고 rank는 버린다
  ④ HnItemService.createItems(인기글, 최신글)
       - 모든 순위를 비우고, 인기글은 받은 rank 그대로 저장                ← 바뀜
  → CollectResult(저장, 중복, 건너뜀)
```

예: 3위 글이 삭제된 글이면 1·2·4위만 저장된다. 4위 글은 3위로 당겨지지 않고 4위다. 3위 자리는 빈다.

## 핵심 메서드

### `CollectRun.requestItem()`

- 하는 일: 글 하나를 받다가 `BusinessException`이 나면 빈 결과로 바꾼다. 빈 결과는 기존 흐름대로 건너뜀으로 센다.
- 왜: 정책이 "일부 글의 상세 요청이 실패하면 그 글만 건너뛰고 나머지는 저장한다. 실패 횟수는 번호 목록 요청이 실패했을 때만 늘린다"이다. 번호 목록 요청은 이 메서드를 거치지 않아서, 실패하면 지금처럼 수집 실패로 올라간다.
- 실패 원인(상태 코드 등)은 `HackerNewsClient`가 `warn` 로그로 남긴다. 실패한 글도 캐시에 넣어 같은 수집 안에서 다시 부르지 않는다.

```java
try {
    return hackerNewsClient.findItem(context.url(), hnId);
} catch (BusinessException e) {
    return Optional.empty();
}
```

### `CollectRun.fetchItems()`

- 하는 일: 번호 목록의 자리(index + 1)를 rank로 붙인다. 저장하지 않는 글은 목록에서 빠지기만 한다.
- 왜: 정책이 "인기글이면 그 자리는 비우고 순위를 당기지 않는다"이다. 전에는 서비스가 걸러진 뒤 목록의 순서로 순위를 매겨서 뒤 글이 당겨졌다.

```java
int rank = index + 1;
item.ifPresentOrElse(found -> items.add(new RankedHnItem(rank, found)), () -> skippedCount++);
```

### `HnItemService.rankByHnId()`

- 하는 일: 인기글의 순위를 목록 순서가 아니라 `RankedHnItem.rank()`에서 가져온다.
- 왜 `CollectedHnItem`에 순위 칸을 더하지 않았나: 최신글에는 늘 null이 들어가 뜻이 흐려진다. 순위는 인기글에만 있는 값이라 인기글을 감싸는 DTO로 따로 뒀다.

```java
topItems.forEach(ranked -> topRanksByHnId.putIfAbsent(ranked.item().hnId(), ranked.rank()));
```

## 다른 사람이 쓰는 법

- `HnItemService.createItems(topItems, newItems)`: 인기글은 `RankedHnItem`으로 넘긴다. 순위를 1부터 빈틈없이 줄 필요는 없다. 받은 rank를 그대로 저장한다.
- HN 출처 줄 SQL은 `docs/issues/85-hacker-news-collector.md`에 있다. 수집 주기 `0 */30 * * * *`, 하루 한도 2100이다.

## 한계·다음 이슈

- 글 하나의 상세 요청이 실패해도 그 호출은 QuotaGuard 호출 수에 들어간다. 실제로 HN을 불렀기 때문이다.
- 테스트는 가짜 HN 서버로만 확인했다. 실제 HN에서 상세 실패나 중간 삭제 글이 나오는 상황은 일부러 만들 수 없다.
- 하루 한 번 화면에서 빠진 글 정리(COLLECT-14, POL-FEED-16)는 다음 이슈에서 한다.
- HN 조회 API 주소를 명세(`/api/public/tech-feeds/hacker-news/top`, `/latest`)대로 바꾸는 일은 따로 이슈를 만든다.
