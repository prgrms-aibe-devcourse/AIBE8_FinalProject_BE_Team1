# #200 RSS 수집이 끝나면 실시간 목록 캐시 지우기

- 이슈: #200 · 담당: 태민 · 작성일: 2026-12-17

## 한 줄 요약

RSS 수집으로 새 뉴스 기사가 1건 이상 저장되면 실시간 블록 목록 캐시 6개를 지운다. 그래서 새 기사가 TTL(10분)을 기다리지 않고 바로 보인다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `NewsListCache.evict(Block)`: 그 블록의 카테고리별 키 6개를 한 번에 지운다 |
| 바뀐 것 | `RssNewsListener.register()`: 기사 등록 반복문이 끝난 뒤 SAVED가 1건 이상이면 `evict(Block.REALTIME)` |

## 흐름

```
CollectScheduler → CollectService.collect() → CollectCompletedEvent 발행
 → RssNewsListener.handle()
      새 글 목록이 비었거나 출처가 NEWS가 아님 → 끝 (캐시 그대로)
      글마다 NewsArticleService.createNewsArticle() → SAVED, SKIPPED, EXCLUDED 집계
      SAVED가 1건 이상 → NewsListCache.evict(Block.REALTIME)
           ① 캐시가 꺼져 있으면 → 아무것도 안 함
           ② news:list:{AI~ETC}:REALTIME 6개를 delete 한 번으로 지움
           ③ Redis 실패(DataAccessException) → WARN 로그만 남김. TTL 10분이 맞춰 줌
      "RSS 뉴스 등록 sourceId= 저장= ..." 로그
 → 다음 목록 요청이 DB에서 읽어 캐시를 다시 채움
```

## 핵심 메서드

### `NewsListCache.evict(Block)`

- 하는 일: 블록 하나의 캐시를 카테고리 구분 없이 모두 지운다.
- 왜: 새 기사의 카테고리만 골라 지우는 방법(A안)은 사건 묶기로 대표가 바뀌면 예전 대표의 카테고리까지 모아야 한다(COLLECT-P28). 블록 단위로 지우면 대표가 어떻게 바뀌든 맞다. 캐시 이슈 4(NewsData 성공 시 실시간 캐시 삭제)도 같은 메서드를 쓴다. 자세한 비교는 #200 설계 결정 댓글에 있다.

```java
List<String> keys = Arrays.stream(Category.values())
        .map(category -> keyOf(category, block))
        .toList();
redisTemplate.delete(keys);
```

### `RssNewsListener.register()`의 삭제 조건

- 하는 일: 이번 수집에서 실제로 저장된 기사가 있을 때만 지운다.
- 왜: 건너뜀(이미 등록)과 제외(키워드 없음)만 있으면 목록이 바뀌지 않는다. 그때 지우면 캐시만 헛되이 비워진다. 모든 등록이 끝난 뒤 한 번만 지워서, 기사마다 지우지 않는다.

```java
if (counts.getOrDefault(SAVED, 0) > 0) {
    newsListCache.evict(Block.REALTIME);
}
```

## 다른 사람이 쓰는 법

- 뉴스 목록에 보이는 기사를 바꾸는 코드는 끝난 뒤 `NewsListCache.evict(블록)`을 부른다. 미리 채우지 않아도 다음 요청이 채운다.
- 캐시가 꺼져 있으면(`readme.news.list-cache.enabled=false`) `evict`도 아무것도 하지 않는다.

## 한계·다음 이슈

- NewsData 기사 저장 뒤 뉴스 블록 캐시 삭제는 NewsData 저장 연결 이슈에서 한다.
- NewsData 수집 성공 시 실시간 캐시 삭제(기준선 이동)는 마지막 성공 시각 메서드가 생긴 뒤에 한다.
- 3일 정리 뒤 두 블록 캐시 삭제는 NEWS-05에서 한다.
- 바쁜 시간대에는 RSS 수집(5분 간격)마다 실시간 캐시 6개가 모두 비워진다. 실제 HIT/MISS 비율은 부하 테스트에서 확인한다.
