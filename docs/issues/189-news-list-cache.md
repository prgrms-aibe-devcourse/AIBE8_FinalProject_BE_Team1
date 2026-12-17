# #189 카테고리 기사 목록 첫 페이지 Redis 캐시

- 이슈: #189 · 담당: 태민 · 작성일: 2026-12-17

## 한 줄 요약

카테고리 기사 목록의 첫 페이지(cursor 없는 요청)를 카테고리와 블록마다 Redis에 10분 동안 저장해 두고 DB 대신 돌려준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `NewsListCache`: 캐시를 읽고, 없으면 불러와서 저장한다 (`getOrLoad`) |
| 새 클래스 | `NewsListCacheProperties`: 설정값 `readme.news.list-cache.enabled`, `ttl` |
| 바뀐 것 | `NewsListService.getNews()`: cursor가 없으면 캐시를 거치고, 있으면 DB만 조회한다 |
| 바뀐 것 | `application.yml`: `readme.news.list-cache.enabled: true`, `ttl: 10m` |
| 패키지 이동 | NewsData 수집 클래스 10개를 `news/service/newsdata`로 옮겼다. 패키지 이동만 했고 로직은 그대로다 |

## 흐름

```
GET /api/public/news?category=AI&block=REALTIME[&cursor=...]
 → NewsController.getNews()
 → NewsListService.getNews()
      cursor 있음 → load() → DB 조회 (캐시를 읽지도 쓰지도 않음)
      cursor 없음 → NewsListCache.getOrLoad(category, block, loader)
          ① enabled=false → loader로 DB 조회만 함 (Redis 안 거침)
          ② 키 news:list:{category}:{block} 읽기
               값 있음 → JSON을 CursorResponse로 바꿔서 바로 반환
               Redis 실패, JSON 깨짐 → WARN 로그 남기고 없는 것으로 봄
          ③ loader로 DB 조회
          ④ 결과를 JSON으로 TTL과 함께 저장 (실패하면 WARN 로그만 남김)
 → 200 응답 (캐시가 실패해도 응답은 DB 결과로 나간다)
```

## 핵심 메서드

### `NewsListCache.getOrLoad()`

- 하는 일: 찾고, 없으면 불러오고, 저장하는 흐름을 한 메서드에서 처리한다.
- 왜: 호출하는 쪽 흐름이 늘 같아서 캐시 안으로 옮겼다. 그래서 서비스는 한 줄이고, 꺼짐 확인도 한 곳에만 있다. loader가 `Supplier`라서 캐시를 맞히면 DB 조회 자체가 일어나지 않는다. 자세한 내용은 #189 설계 결정 댓글에 있다.

```java
if (!properties.enabled()) {
    return loader.get();
}
CursorResponse<NewsResponse> cached = read(key);
if (cached != null) {
    return cached;
}
```

### `NewsListCache.read()` / `write()`

- 하는 일: Redis 예외(`DataAccessException`)와 JSON 변환 예외(`JacksonException`)를 잡아 로그만 남긴다.
- 왜: 캐시가 없어도 API는 정상 동작해야 한다 (NEWS-P13). 캐시 실패를 요청 실패로 바꾸지 않는다.

```java
} catch (DataAccessException | JacksonException e) {
    log.warn("뉴스 목록 캐시 조회 실패 key={}", key, e);
    return null;
}
```

### `NewsListService.getNews()`

- 하는 일: cursor가 없을 때만 캐시를 쓴다.
- 왜: 사용자 대부분은 첫 페이지만 본다. 다음 페이지는 cursor 값마다 키가 달라져서 캐시해도 맞힐 일이 적다.

```java
if (cursorValue == null || cursorValue.isBlank()) {
    return newsListCache.getOrLoad(category, block, () -> load(category, block, NewsCursor.first()));
}
return load(category, block, NewsCursor.decode(cursorValue));
```

## 다른 사람이 쓰는 법

- 설정값 `readme.news.list-cache.enabled`: `false`면 캐시를 끈다. 부하 테스트에서 켠 상태와 끈 상태를 비교할 때 쓴다.
- 설정값 `readme.news.list-cache.ttl`: 기본값은 `10m`이다 (COLLECT-P31).
- 테스트와 로컬 앱은 같은 Redis를 쓴다. 목록 캐시를 검사하는 테스트는 시작 전에 `news:list:*` 키를 지운다.

## 헷갈리기 쉬운 것

- `TypeReference<CursorResponse<NewsResponse>>`: 제네릭 타입은 실행 중에 지워진다. 그래서 `CursorResponse.class`만으로는 안의 `NewsResponse`를 알 수 없다. 익명 클래스로 전체 타입을 넘겨 Jackson이 알 수 있게 한다.
- `Supplier<T>`: 값을 바로 넘기지 않고 "값을 만드는 방법"을 넘긴다. `get()`을 부를 때만 실행된다.

## 한계·다음 이슈

- 수집 뒤 캐시를 지우지 않는다. 새 기사는 최대 10분 늦게 첫 페이지에 보인다. 캐시 삭제는 다음 이슈(COLLECT-P30)에서 한다.
- 캐시 전후 응답 시간, HIT/MISS 비율, DB 부하는 부하 테스트 이슈에서 잰다.
- 실제 Redis가 끊긴 상태는 목(mock) 단위 테스트로만 확인했다.
