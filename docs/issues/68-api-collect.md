# #68 API 출처 하나 수집하고 수집 기록 남기기

- 이슈: #68 · 담당: 현정 · 작성일: 2026-12-09

## 한 줄 요약

CollectService가 API 출처를 collectorKey에 맞는 ApiCollector로 수집하고 collect_log에 RUNNING에서 SUCCESS나 FAILED와 call_count를 남긴다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `CollectLog` · `recordCallCount()` 추가 |
| 바뀐 것 | `CollectService` · API 출처를 `ApiCollectorRegistry`로 찾은 수집기로 수집 · 호출 수 기록 |
| 테스트 | `CollectServiceTest` · API 출처 4개 추가 · 낡은 테스트 1개 삭제 |

## 흐름

```
CollectService.collect(sourceId, triggerType)
  ① 출처가 없으면 SOURCE_NOT_FOUND_EXCEPTION (기록 없음)
  ② 꺼진 출처면 SOURCE_DISABLED_EXCEPTION (기록 없음)
  ③ collect_log에 RUNNING 저장
  ④ 형식별 수집
       RSS_2_0 · ATOM → RssCollector.collect(source)
       API → collectApi(source, collectLog)
              시작 날짜 기억 → before = QuotaGuard.todayCount()
              → ApiCollectorRegistry.get(collectorKey).collect(context)
              → finally: after = QuotaGuard.todayCount() → 끝 날짜 확인
                         같은 날이면 recordCallCount(after - before)
  ⑤ 성공하면 succeed() · 실패하면 fail()
  ⑥ collect_log 다시 저장 (SUCCESS나 FAILED)
```

## 핵심 메서드

### `CollectService.collectApi(source, collectLog)`

- 하는 일: 수집 전후로 Redis의 오늘 호출 수를 읽고 그 차이를 call_count로 남긴다.
- 수집기는 API를 부르기 전마다 `QuotaGuard.tryAcquire()`로 카운터를 올린다.
- `collectApi()`는 카운터를 읽기만 한다.
- `finally`에서 기록해서 수집이 실패해도 그때까지 부른 횟수가 남는다.

```java
LocalDate startDate = LocalDate.now(SEOUL);
int before = quotaGuard.todayCount(source.getId());
try {
    return apiCollectorRegistry.get(source.getCollectorKey()).collect(context);
} finally {
    int after = quotaGuard.todayCount(source.getId());
    if (startDate.equals(LocalDate.now(SEOUL))) collectLog.recordCallCount(after - before);
}
```

## 다른 사람이 쓰는 법

- API 출처는 `source.format`을 `API`로 두고 `source.collector_key`에 수집기의 `collectorKey()`와 같은 값을 넣는다. (예: `HACKER_NEWS`)
- 수집기는 `ApiCollector`를 구현하고 `@Component`로 등록하면 `ApiCollectorRegistry`가 찾는다.
- 수집기 안에서 API를 부르기 전마다 `quotaGuard.tryAcquire(context)`를 불러야 call_count에 잡힌다.
- 수집기가 예외를 던지면 `CollectService`가 FAILED로 바꿔 기록한다. 수집기가 직접 collect_log를 고치지 않는다.
- `context.collectLogId()`는 이번 실행의 collect_log id다.

## 헷갈리기 쉬운 것

**등록되지 않은 collectorKey**
- 맞는 수집기가 없으면 RUNNING 뒤에 FAILED로 남는다.
- error_message는 "출처에 맞는 API 수집기를 찾을 수 없습니다."이고 call_count는 0이다.
- 없는 출처 · 꺼진 출처처럼 기록 없이 거절하지 않는다. 스케줄러가 돌릴 때는 예외를 받아 줄 곳이 없어서 기록에 남아야 알아챌 수 있다.

**call_count가 NULL인 경우**
- RSS·Atom 출처는 항상 NULL이다.
- API 출처도 수집이 자정을 넘기면 NULL이다.
- Redis 하루 카운터는 날짜별 키이고 자정에 지워진다. 자정을 넘기면 before는 어제 키에서 읽고 after는 오늘 키에서 읽어서 뺄 수 없다.
- 시작 날짜는 before를 읽기 전에 구하고 끝 날짜는 after를 읽은 뒤에 구한다. 그래야 읽는 순간 날짜가 바뀌어도 다른 날 카운터끼리 빼지 않는다.
- call_count는 기록일 뿐이고 한도는 Redis 카운터가 지키니까 NULL이어도 한도에는 영향이 없다.

## 확인 결과

- `./gradlew spotlessCheck test`가 통과했다.
- `CollectServiceTest`는 가짜 수집기 `TEST_API`가 실제 `QuotaGuard`로 로컬 Redis 카운터를 올리게 해서 성공 · 수집기 실패 · 없는 key · context 값을 확인한다.
- 실제 Hacker News 출처로 `collect()`를 한 번 불렀다. (2026-12-09 · 임시 테스트로 돌리고 지움)

| 상태 | call_count | 저장 | 중복 | 버림 | 걸린 시간 | Redis 오늘 카운터 |
| --- | --- | --- | --- | --- | --- | --- |
| SUCCESS | 42 | 40 | 0 | 0 | 약 8.7초 | 42 |

- call_count 42는 번호 목록 2번과 글 상세 40번이다.

## 한계·다음 이슈

- 같은 출처를 동시에 수집하면 call_count가 상대 실행의 호출 수까지 함께 센다.
  - 동시 실행 잠금은 스케줄러·수동 수집 API 이슈에서 출처 하나 단위로 만든다.
  - 그 이슈에서 거절과 건너뜀도 collect_log에 남긴다.
- 자정을 넘긴 실행은 call_count를 남기지 않는다.
  - API 출처는 스케줄 시각을 자정을 넘기지 않게 잡는다. (NewsData 06시 · 18시 · Hacker News 자정)
  - 관리자가 23시 59분쯤 수동 수집을 누를 때만 생긴다.
- `finally`에서 after를 읽다가 Redis 예외가 나면 수집기의 원래 예외가 가려지고 error_message에 Redis 쪽 예외 이름이 남는다.
- 출처 등록은 아직 방법이 없다. 출처 관리 API를 만들지 SQL로 넣을지는 팀 회의에서 정한다.
- 서버가 수집 도중 꺼지면 collect_log가 RUNNING으로 남는다. 스케줄러를 붙일 때 정한다.
