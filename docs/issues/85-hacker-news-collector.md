# #85 Hacker News 수집기(HackerNewsCollector)

- 이슈: #85 · 담당: 지웅 · 작성일: 2026-12-08

## 한 줄 요약

#63의 ApiCollector를 구현해 Hacker News 공식 API에서 인기글 10개와 최신글 30개를 받아 hn_item에 저장하는 수집기를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `service/HackerNewsCollector` — `ApiCollector` 구현. `collectorKey()`는 `HACKER_NEWS` |
| 새 클래스 | `service/HackerNewsClient` — HN API 호출만 맡는다. 실패하면 `BusinessException`으로 바꿔 던진다 |
| 새 DTO | `dto/HnApiItem` — HN item API 응답(id, type, title, url, time, deleted, dead) |
| 바뀐 것 | `ErrorCode` — 지웅 구역에 `HN_API_CALL_FAILED_EXCEPTION`(502) 추가 |
| 바뀐 것 | `build.gradle` — `spring-boot-starter-restclient`, 테스트용 `spring-boot-starter-restclient-test` 추가 |
| 바뀐 것 | `application.yml` — `spring.http.clients.connect-timeout: 5s`, `read-timeout: 10s` |
| 테스트 | `service/HackerNewsCollectorTest` — 6개 |

- 두 클래스는 #95 패키지 규칙의 `service`(서비스가 쓰는 도메인 로직 클래스)에 두었다. 규칙 표에 외부 API 클라이언트·수집기 자리가 따로 없어서다.

## 흐름

```
(#68의 수집 실행) → HackerNewsCollector.collect(context)
     ① QuotaGuard 확인 → topstories.json으로 인기글 id 목록 → 앞 10개
     ② 글마다 QuotaGuard 확인 → item/{id}.json
          - story가 아니거나, 삭제·죽은 글이거나, 없는 id면 건너뜀(skipped +1)
          - 작성 시각(Unix 초)을 서울 시각 LocalDateTime으로 바꾼다
     ③ 인기글 도중 한도에 걸렸으면: 받은 인기글은 버리고(skipped에 더함) 빈 목록으로 넘긴다 → 지난 순위 유지
     ④ newstories.json으로 최신글 id 앞 30개 → ②와 같이 (인기글에서 이미 부른 글은 다시 부르지 않음)
          - 한도에 걸리면 그 자리에서 멈추고 받은 만큼만 넘긴다
     ⑤ HnItemService.createItems(인기글, 최신글) → CollectResult(저장, 중복, 건너뜀)
     
     HN 호출 실패(연결 실패, 4xx·5xx, 시간 초과) → BusinessException(HN_API_CALL_FAILED_EXCEPTION, 502)
       → #68 쪽에서 수집 실패로 기록
```

## 핵심 메서드

### `HackerNewsCollector.collect()`

- 하는 일: 인기글·최신글을 차례로 받아 한 번에 저장하고 건수를 돌려준다.
- 왜: 한도에 걸리는 건 오류가 아니라 예상한 상황이라(#63) 예외 없이 받은 만큼 저장한다. 인기글을 10개 다 받지 못했는데 순위를 다시 매기면 일부 글만 순위를 갖게 되므로, 그때는 인기글을 넘기지 않아 지난 순위를 그대로 둔다(`createItems`는 인기글이 빈 목록이면 순위를 지우지 않는다).

```java
List<CollectedHnItem> topItems = run.fetchItems(hackerNewsClient::getTopStoryIds, TOP_ITEM_COUNT);
if (run.isQuotaExhausted()) {
    run.discard(topItems);
    topItems = List.of();
}
```

### `CollectRun.fetchItem()`

- 하는 일: 글 하나를 받기 전에 QuotaGuard로 한도를 확인하고, 이미 받은 글은 다시 부르지 않는다.
- 왜: 같은 글이 인기글과 최신글에 모두 있을 수 있다. 한 번만 불러 호출 한도를 아낀다. `CollectRun`(수집 한 번의 상태)은 수집마다 새로 만들어서 수집기 빈(bean)에 상태가 남지 않는다.

```java
if (fetchedItemsByHnId.containsKey(hnId)) {
    return fetchedItemsByHnId.get(hnId);
}
if (!acquireQuota()) {
    return Optional.empty();
}
```

### `HackerNewsClient.call()`

- 하는 일: HN 호출에서 난 `RestClientException`을 로그로 남기고 `BusinessException`으로 바꿔 던진다.
- 왜: 수집기 밖(#68)에서는 RestClient를 몰라도 우리 예외 하나만 보면 되게 한다. `BusinessException`에 원인 예외를 담는 생성자가 없어서 원래 오류(상태 코드 등)는 로그에만 남는다.

```java
} catch (RestClientException e) {
    log.warn("Hacker News API 호출 실패: {}", url, e);
    throw new BusinessException(ErrorCode.HN_API_CALL_FAILED_EXCEPTION);
}
```

## 다른 사람이 쓰는 법

- 외부 API를 부를 때는 `RestClient.Builder`를 생성자로 받아 `build()`한다. 스프링이 만든 빌더라 `application.yml`의 대기 시간(연결 5초, 읽기 10초)이 모든 클라이언트에 똑같이 걸린다.
- HN 출처(source) 줄은 코드로 등록하지 않고, 필요할 때 DB에 SQL로 직접 넣는다 (collect 담당 현정과 정함).
  - 한 번 수집에 최대 42번 부르므로(목록 2 + 글 40) 하루 한도는 하루 수집 횟수 × 42 이상으로 잡는다. 아래는 정책(POL-FEED-03) 수집 주기 30분(48번 × 42 = 2,016) 기준이다. (#102에서 고침)

```sql
INSERT INTO source (name, url, format, domain, collect_cron, daily_limit, collector_key, enabled, created_at, updated_at)
VALUES ('Hacker News', 'https://hacker-news.firebaseio.com/v0', 'API', 'TECH_FEED',
        '0 */30 * * * *', 2100, 'HACKER_NEWS', true, NOW(6), NOW(6));
```

## 헷갈리기 쉬운 것

- `RestClient`: 스프링의 HTTP 호출 도구. Boot 4에서는 `spring-boot-starter-restclient`를 따로 넣어야 `RestClient.Builder` 빈이 생긴다.
- `@AutoConfigureMockRestServiceServer` + `MockRestServiceServer`: 테스트에서 진짜 HN 대신 정해 둔 응답을 돌려주는 가짜 서버. 기대한 순서와 다른 요청이 오거나 기대하지 않은 요청이 오면 테스트가 실패한다. 그래서 "공통 글은 한 번만 부른다"도 이걸로 확인한다.
- `spring.http.clients.*`: 클라이언트마다 requestFactory를 따로 만들면 테스트의 가짜 서버를 덮어쓰게 되어, 대기 시간은 공용 설정으로 걸었다.

## 한계·다음 이슈

- 수집기를 불러 실행하고 collect_log에 기록하는 일은 #68에서 한다. 스케줄러는 그다음 이슈다.
- `BusinessException(ErrorCode, Throwable cause)` 생성자가 생기면 원인 예외를 담도록 바꾼다 (global, 팀장 요청 필요).
- 원문 url이 1000자를 넘으면 저장이 실패한다 (`link` 길이 1000).

