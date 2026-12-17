# #196 Hacker News 글 키워드 태그 저장

- 이슈: #196 · 담당: 지웅 · 작성일: 2026-12-16

## 한 줄 요약

HN 글을 새로 저장할 때 제목에서 키워드를 찾아 `hn_item_tag`에 저장하고, 화면에서 빠진 글을 지울 때 태그를 먼저 지우게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 테이블 | `V20261217_1651__create_hn_item_tag.sql` — `hn_item_tag`(hn_item_id FK · keyword_id, 둘을 묶어 유니크) |
| 새 엔티티 | `HnItemTag` — HN 글에 걸린 키워드. 키워드는 keyword 도메인 데이터라 id만 둔다 (뉴스의 `NewsTag`와 같은 모양) |
| 새 저장소 | `HnItemTagRepository.deleteAllOfHiddenItems()` — 정리에서 지울 글의 태그를 한 번에 지운다 |
| 바뀐 것 | `HnItemService.createItems()` — 새로 저장한 글에 키워드 태그를 붙인다 |
| 바뀐 것 | `HnItemService.deleteHiddenItems()` — 태그를 먼저 지우고 글을 지운다 |

## 흐름

```
HackerNewsCollector.collect() → HnItemService.createItems(인기 순위, 새 글)
     ① 순위 갱신, 새 글 저장 (#194)
     ② 새로 저장한 글마다 KeywordService.match(제목, null) → 걸린 keywordId마다 HnItemTag 저장
        (이미 저장돼 있던 글은 다시 붙이지 않는다)

HnItemCleanupScheduler(매일 04시) → HnItemService.deleteHiddenItems()
     ① 최신 50개의 id를 구한다 (비었으면 0을 돌려주고 끝)
     ② 지울 글(순위 없음 + 최신 50개 밖)의 태그를 먼저 지운다
     ③ 글을 지운다            ← ②를 빼면 FK 때문에 삭제가 실패한다
```

## 핵심 메서드

### `HnItemService.saveKeywordTags()`

- 하는 일: 새로 저장한 글의 제목으로 키워드를 찾아 태그를 만든다.
- 왜: HN 글에는 요약이 없어서 제목만 넘긴다. 영어 표기는 키워드 별칭(`keyword_alias`)에 있어서 영어 제목도 걸린다. 키워드 판단은 키워드 도메인 Service(`match`)에 맡긴다.

```java
items.stream()
        .flatMap(item -> keywordService.match(item.getTitle(), null).keywordIds().stream()
                .map(keywordId -> new HnItemTag(item, keywordId)))
        .toList();
```

### `HnItemTagRepository.deleteAllOfHiddenItems()`

- 하는 일: 정리에서 지울 글과 같은 조건(순위 없음 + 최신 목록 밖)의 글에 달린 태그를 벌크 DELETE로 지운다.
- 왜: 글 삭제도 벌크 DELETE라 JPA cascade가 돌지 않는다. 같은 트랜잭션에서 태그를 먼저 지워야 FK에 걸리지 않는다.

```java
delete from HnItemTag t
where t.hnItem.id in (select h.id from HnItem h where h.topRank is null and h.id not in :keepIds)
```

## 헷갈리기 쉬운 것

- 벌크 DELETE(`@Query("delete ...")`)는 엔티티를 불러오지 않아서 `cascade`나 `orphanRemoval`이 동작하지 않는다. 자식 테이블을 직접 먼저 지워야 한다.

## 한계·다음 이슈

- 태그는 키워드 도메인 시드(현재 20개 남짓)만큼만 붙는다. 실제 수집에서 78개 중 10개 글에 태그가 붙었다(AI 8, LLM 1, 제미나이 1).
- 제목만 보고 판단해서 오탐이 있을 수 있다. 예: `Gemini Decision 2`가 제미나이로 걸렸다. 키워드 · 별칭 조정은 키워드 도메인(태민님) 영역이다.
- 다음 이슈: 테크 피드 구독 · 해제 API와 구독한 글 모아 보기 API. GeekNews 태그는 현정님 `ArticleService` 메서드가 생긴 뒤.
