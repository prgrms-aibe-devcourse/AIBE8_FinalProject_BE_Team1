# #63 API 수집기 인터페이스(ApiCollector)와 호출 한도(QuotaGuard) 추가

- 이슈: #63 · 담당: 현정 · 작성일: 2026-12-07

## 한 줄 요약

담당자가 API 수집기를 구현할 공통 인터페이스와 출처별 호출 한도를 Redis로 세는 QuotaGuard를 collect 패키지에 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 인터페이스 | `ApiCollector` — `collectorKey()`(= `source.collector_key`) · `collect(ApiCollectContext)` |
| 값 | `ApiCollectContext(sourceId, collectLogId, url, dailyLimit)` · `CollectResult(savedCount, duplicateCount, skippedCount)` |
| 찾기 | `ApiCollectorRegistry` — 등록된 구현을 collectorKey로 찾고 없으면 `API_COLLECTOR_NOT_FOUND_EXCEPTION` |
| 한도 | `QuotaGuard.tryAcquire(context)` 하루 한도만 · `tryAcquire(context, rateLimit, ratePeriod)` 하루 + 짧은 시간 한도 · `todayCount(sourceId)` |
| 결과 | `QuotaDecision(status, resetAt)` · `QuotaStatus`(ALLOWED, DAILY_LIMIT_EXCEEDED, RATE_LIMIT_EXCEEDED) |
| 에러 코드 | `ErrorCode` 현정 구역에 `API_COLLECTOR_NOT_FOUND_EXCEPTION` |

## 담당자 수집기 쓰는 법

```java
@Component
public class NewsdataCollector implements ApiCollector {

    private static final int RATE_LIMIT = 30;
    private static final Duration RATE_PERIOD = Duration.ofMinutes(15);

    @Override
    public String collectorKey() {
        return "NEWSDATA";
    }

    @Override
    public CollectResult collect(ApiCollectContext context) {
        QuotaDecision decision = quotaGuard.tryAcquire(context, RATE_LIMIT, RATE_PERIOD);
        switch (decision.status()) {
            case ALLOWED -> { /* API 호출 */ }
            case RATE_LIMIT_EXCEEDED -> { /* resetAt까지 기다리거나 이번 실행을 끝냄 */ }
            case DAILY_LIMIT_EXCEEDED -> { /* 오늘은 멈춤 */ }
        }
        ...
    }
}
```

## Redis 키

| 키 | 값 | 사라지는 때 |
| --- | --- | --- |
| `quota:{sourceId}:{날짜}` | 오늘 호출 수 | 다음 날 0시 (Asia/Seoul) |
| `quota:{sourceId}:rate` | 짧은 시간 안의 호출 수 | 첫 호출부터 ratePeriod 시간 뒤 |

## 왜 이렇게 했는가

- **예외 대신 결과 값을 돌려준다.** 한도에 걸리는 것은 오류가 아니라 예상한 상황이다. 결과 값이면 수집기가 그때까지 저장한 건수로 정상 종료할 수 있다.
- **막힌 이유(QuotaStatus)와 풀리는 시각(resetAt)을 함께 돌려준다.** 이유만 있으면 짧은 시간 한도에서 얼마나 기다릴지 몰라 계속 다시 묻게 되고 시각만 있으면 왜 막혔는지 알 수 없다.
- **두 한도 확인과 카운터 올리기를 Lua 스크립트 하나로 처리한다.** 스크립트가 도는 동안 다른 명령이 끼어들지 않아서 스케줄 수집과 수동 수집이 동시에 확인해도 한도를 넘지 않는다. 막힌 시도는 어느 카운터도 올리지 않는다.
- **하루 한도를 먼저 확인한다.** 하루 한도에 걸리면 짧은 시간을 기다려도 소용없기 때문이다.
- **짧은 시간 한도 값은 source 칸이 아니라 수집기가 넘긴다.** 지금 이 한도가 있는 출처는 NewsData 하나뿐이라 칸을 만들면 나머지 행이 모두 NULL이다.
- **ApiCollectContext에 dailyLimit을 더했다.** QuotaGuard가 호출마다 DB에서 source를 다시 읽지 않게 하려고 한도 값을 함께 넘긴다.

## 확인 결과

- `./gradlew build` 통과 (컴파일 + 테스트 + Spotless)
- `ApiCollectorRegistryTest` 2개 · `QuotaGuardTest` 5개 통과 (로컬 Redis 사용)
- 등록된 ApiCollector가 하나도 없어도 서버가 뜨는 것을 `@SpringBootTest`로 확인했다.

## 한계·다음 이슈

- 하루 기준은 한국 시간 0시다. NewsData가 크레딧을 다른 시각(예: UTC 0시)에 초기화한다면 기준을 맞춰야 한다.
- 스케줄러가 출처를 골라 `ApiCollector`를 부르고 collect_log를 기록하는 흐름과 같은 출처 동시 실행 잠금은 "출처 하나 수집" 이슈에서 만든다.
