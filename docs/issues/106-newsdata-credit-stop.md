# #106 NewsData.io 수집기 크레딧 멈춤과 실패 처리

- 이슈: #106 · 담당: 태민 · 작성일: 2026-12-09

## 한 줄 요약

NewsData.io에 요청하기 전에 크레딧과 호출 한도를 확인해서, 요청할지, 기다릴지, 멈출지(멈춘 이유)를 정하는 부품을 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 enum | `NewsDataStopReason` — 멈춘 이유 6가지와 회차 전체를 멈추는지(`stopsRun`) |
| 새 클래스 | `NewsDataCreditBudget` — 회차 100, 카테고리 20 크레딧을 세고 한도면 멈춘 이유를 돌려준다 |
| 새 클래스 | `NewsDataQuotaGate` — QuotaGuard 결과로 허락, 대기, 하루 한도 멈춤을 나눈다 |
| 새 인터페이스 | `NewsDataWaiter` — 한도가 풀리는 시각까지 기다린다 |
| 새 클래스 | `SleepingNewsDataWaiter` — `NewsDataWaiter`의 실제 구현. `Thread.sleep`으로 기다린다 |
| 바뀐 것 | `ErrorCode` — `NEWSDATA_WAIT_INTERRUPTED_EXCEPTION` 추가 |

## 흐름

수집기(다음 이슈)가 페이지 하나를 요청하기 전마다 이 순서로 확인한다.

```
NewsDataCreditBudget.checkBeforeRequest()
     ① 회차에서 100크레딧을 썼으면 → RUN_CREDIT_EXHAUSTED (회차 끝)
     ② 이 카테고리에서 20크레딧을 썼으면 → CATEGORY_CREDIT_EXHAUSTED (다음 카테고리로)
→ NewsDataQuotaGate.acquire(context)
     QuotaGuard.tryAcquire(context, 30, 15분)
     ├ ALLOWED → 빈 값 (요청해도 된다)
     ├ DAILY_LIMIT_EXCEEDED → DAILY_CREDIT_EXHAUSTED (회차 끝)
     └ RATE_LIMIT_EXCEEDED → waiter.waitUntil(resetAt) 뒤 QuotaGuard를 다시 부른다
          (기다리다 인터럽트되면 NEWSDATA_WAIT_INTERRUPTED_EXCEPTION, 500)
→ 요청을 보낸 뒤 NewsDataCreditBudget.use() (오류가 나도 보낸 요청은 센다)
→ 카테고리가 바뀌면 NewsDataCreditBudget.startNextCategory()
```

## 핵심 메서드

### `NewsDataCreditBudget.checkBeforeRequest()`

- 하는 일: 회차 한도를 먼저 보고, 다음에 카테고리 한도를 본다.
- 왜: 두 한도에 동시에 닿으면 회차를 끝내야 한다. 카테고리 한도를 먼저 보면 다음 카테고리로 넘어가 한 번 더 확인하게 된다.

```java
if (runUsed >= RUN_LIMIT) {
    return Optional.of(NewsDataStopReason.RUN_CREDIT_EXHAUSTED);
}
if (categoryUsed >= CATEGORY_LIMIT) {
    return Optional.of(NewsDataStopReason.CATEGORY_CREDIT_EXHAUSTED);
}
```

### `NewsDataQuotaGate.acquire(context)`

- 하는 일: 15분 한도에 걸리면 풀리는 시각까지 기다린 뒤 다시 확인한다. 허락이나 하루 한도가 나올 때까지 반복한다.
- 왜: 15분 한도는 기다리면 풀리므로 회차를 끝내지 않고 같은 페이지를 이어 받는다. 하루 한도는 자정까지 안 풀리므로 바로 회차를 끝낸다.

```java
switch (decision.status()) {
    case ALLOWED -> { return Optional.empty(); }
    case DAILY_LIMIT_EXCEEDED -> { return Optional.of(NewsDataStopReason.DAILY_CREDIT_EXHAUSTED); }
    case RATE_LIMIT_EXCEEDED -> waiter.waitUntil(decision.resetAt());
}
```

### `SleepingNewsDataWaiter.waitUntil(resetAt)`

- 하는 일: 서울 시각 기준으로 `resetAt`까지 남은 시간만큼 잔다. 이미 지났으면 바로 돌아온다.
- 왜: 인터럽트(다른 스레드가 이 스레드를 그만 기다리라고 깨우는 신호)를 삼키면 종료 요청이 사라진다. 그래서 인터럽트 상태를 되돌린 뒤 예외로 바꾼다. `RssReader`와 같은 방식이다.

```java
try {
    Thread.sleep(remaining);
} catch (InterruptedException e) {
    Thread.currentThread().interrupt();
    throw new BusinessException(ErrorCode.NEWSDATA_WAIT_INTERRUPTED_EXCEPTION, Map.of("resetAt", String.valueOf(resetAt)));
}
```

## 헷갈리기 쉬운 것

- `NewsDataWaiter`를 인터페이스로 둔 이유: 테스트에서 실제로 15분을 기다리지 않으려고. `NewsDataQuotaGateTest`는 불린 시각을 리스트에 담는 람다를 넘긴다.
- `SleepingNewsDataWaiter`의 `Clock` 생성자는 같은 패키지에서만 쓴다. 테스트에서 지금 시각을 고정하려는 용도다. 스프링은 인자 없는 생성자를 쓴다.
- `NewsDataStopReason.stopsRun`이 true면 회차 전체를 멈추고, false면 그 카테고리만 멈춘다.

## 한계·다음 이슈

- 아직 수집기에 연결되지 않았다. `NewsDataQuotaGate`와 `NewsDataCreditBudget`은 빈이 아니고, 부르는 곳도 없다.
- #97 머지 후 새 이슈로 진행
  - 오류 종류별 처리 (429는 기다림, 타임아웃과 5xx와 형식 이상은 카테고리 멈춤, 401과 403은 회차 멈춤)
  - 페이지 넘기기와 연결
  - 카테고리별 결과 로그 (쓴 크레딧, 받은 건수, 멈춘 이유)
- 스케줄러 스레드가 1개(기본값)라 15분을 기다리는 동안 다른 수집도 멈춘다. 스레드를 늘릴지, 회차를 작게 자주 돌릴지 현정님, 팀장님과 정한다.
- 이미 저장된 기사에 닿으면 멈추는 조건은 article 저장 방식이 정해진 뒤 추가한다.
