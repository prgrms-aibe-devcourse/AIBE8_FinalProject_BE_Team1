# #250 NewsData 마지막 성공 시각으로 요청 기간과 실시간 기준선 정하기

- 이슈: #250, 담당: 태민, 작성일: 2026-12-21

## 한 줄 요약

NewsData 요청 기간과 실시간 블록 기준선을 임시값 대신 `CollectLogService.findLastSuccessStartedAt`의 마지막 성공 시각으로 정하고, NewsData 수집이 끝나면 실시간 블록 캐시도 지운다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `NewsDataFetchWindow.fromDate()`: 인자 없이 직접 마지막 성공 시각을 찾는다. 있으면 그 시각 - 12시간 - 1시간, 없으면 지금 - 24시간 (리팩토링 목록 ⑪ 해결) |
| 바뀐 것 | `NewsListService.realtimeBaseline()`: 마지막 성공 - 12시간, 없으면 지금 - 3일 (NEWS-P11) |
| 바뀐 것 | `NewsDataCollector.collect()`: finally에서 `evict(Block.NEWS)` 뒤에 `evict(Block.REALTIME)`도 부른다 |
| 새 상수 | `NewsDataCollector.COLLECTOR_KEY = "NEWSDATA"`: `collectorKey()`, 윈도우, 목록 서비스가 같은 값을 쓴다 |

## 흐름

```
수집: CollectScheduler → CollectService.collect()
     → collect_log 저장 (startedAt, 아직 SUCCESS 아님)
     → NewsDataCollector.collect()
          ① fetchWindow.fromDate()
               → CollectLogService.findLastSuccessStartedAt("NEWSDATA")
               → 있으면 그 시각 - 13시간, 없으면 지금 - 24시간
          ② 카테고리마다 요청하고 저장 (#222)
          ③ finally: evict(NEWS), evict(REALTIME)  (성공, 실패 모두)
     → CollectService가 collect_log를 SUCCESS나 FAILED로 바꿔 저장

목록: GET /api/public/news?category=AI&block=REALTIME
     → NewsListService.getNews()
     → 첫 페이지면 캐시(news:list:{category}:{block}, TTL 10분)를 보고, 없을 때만 DB 조회
          → realtimeBaseline(): 마지막 성공 - 12시간, 없으면 지금 - 3일
          → 그 시각 이후 발행된 실시간 기사만 조회
```

## 핵심 메서드

### `NewsDataFetchWindow.fromDate()`

- 하는 일: 이번 회차에 NewsData에 요청할 시작 시각을 정한다.
- 왜: 수집기가 조회해서 `Optional`로 넘기면(A안) 윈도우는 순수 계산 클래스로 남지만 `Optional` 파라미터가 남는다. 요청 기간 정하기를 한 클래스에서 끝내려고 윈도우가 직접 조회한다(B안). 다른 도메인 데이터라 `CollectLogService`로만 조회한다.

```java
return collectLogService.findLastSuccessStartedAt(NewsDataCollector.COLLECTOR_KEY)
        .map(localDateTime -> localDateTime.minus(DELAY).minus(MARGIN))
        .orElseGet(() -> LocalDateTime.now(clock).minus(FIRST_RUN));
```

### `NewsListService.realtimeBaseline()`

- 하는 일: 실시간 블록에 보일 기사의 가장 오래된 발행 시각을 정한다.
- 왜: NewsData는 기사를 12시간 늦게 준다. 마지막 성공 - 12시간 이후는 아직 NewsData에 없을 기사라 실시간 블록이 맡는다 (NEWS-P11). 기록이 없으면 보관된 기사를 모두 보여 주는데, 보관 기간이 3일이라 지금 - 3일을 쓴다. 요청 기간의 `DELAY`와 근거는 같지만 쓰임이 달라 `REALTIME_DELAY` 상수를 따로 뒀다.

```java
return collectLogService.findLastSuccessStartedAt(NewsDataCollector.COLLECTOR_KEY)
        .map(lastSuccess -> lastSuccess.minus(REALTIME_DELAY))
        .orElseGet(() -> LocalDateTime.now(SEOUL).minus(BASELINE_FALLBACK));
```

## 헷갈리기 쉬운 것

- **`NewsDataFetchWindow` 생성자의 `@Autowired`**: 생성자가 두 개다(운영용 public, 테스트에서 `Clock`을 넣는 package-private). 생성자가 하나면 스프링이 그것을 쓰지만, 두 개면 어느 것을 쓸지 몰라 기본 생성자를 찾다가 시작할 때 실패한다. `@Autowired`는 스프링이 쓸 생성자를 지정한다.
- **실시간 캐시를 수집기 finally에서 지울 때 남는 틈**: `CollectService`는 `collect()`가 끝난 뒤에 collect_log를 SUCCESS로 바꿔 저장한다. 그래서 캐시를 지운 뒤 SUCCESS가 저장되기까지 몇 밀리초 동안 목록 요청이 오면, 옛 기준선으로 만든 목록이 다시 캐시에 들어간다. API 출처는 수집 끝 이벤트를 보내지 않아서 수집기 finally가 우리가 지울 수 있는 가장 늦은 곳이다. 겹쳐도 빠졌어야 할 기사 몇 개가 최대 10분 더 보이고, TTL(캐시가 저절로 사라지는 시간, 10분)이 맞춘다.

## 한계·다음 이슈

- 위 틈을 없애려면 API 출처도 SUCCESS 저장 뒤 수집 끝 이벤트를 보내야 한다 (공통 수집 코드 변경이라 이번에는 하지 않음).
- 배포되면 실시간 블록이 "마지막 NewsData 성공 - 12시간" 이후로 짧아진다. 지금까지는 3일 치가 보였다.
