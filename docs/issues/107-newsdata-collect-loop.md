# #107 NewsData.io 수집기 반복 연결과 오류 처리

- 이슈: #107 · 담당: 태민 · 작성일: 2026-12-10

## 한 줄 요약

NewsData.io 수집기가 카테고리마다 페이지를 넘기며 받고, 크레딧 한도와 호출 오류에 따라 기다리거나 그 카테고리만 멈추거나 회차 전체를 멈춘다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `NewsDataCollector` — `ApiCollector` 구현(`NEWSDATA`). 카테고리별 페이지 반복과 멈춤 |
| 새 클래스 | `NewsDataFetchWindow` — 요청에 붙일 `from_date`(이 시각 이후 기사만)를 계산한다 |
| 새 dto | `NewsDataCategoryResult` — 카테고리마다 쓴 크레딧, 받은 기사 수, 멈춘 이유 |
| 바뀐 것 | `NewsDataStopReason.fromError()` — 호출 오류를 멈춘 이유로 바꾼다 |
| 바뀐 것 | `NewsDataClient.fetchNews(query, page)` — `page`, `from_date` 파라미터 추가 |
| 바뀐 것 | `NewsDataQuery` — `fromDate` 추가 |
| 바뀐 것 | `NewsDataCreditBudget.categoryUsed()`, `NewsDataWaiter.waitFor(duration)` 추가 |
| 옮긴 것 | NewsData.io 수집 부품을 `news/service`, `news/enums` 패키지로 옮김 |

## 흐름

```
CollectService.collect(sourceId) → NewsDataCollector.collect(context)
→ collectCategories(context)
     fromDate = fetchWindow.fromDate(빈 값)   (회차마다 한 번)
     카테고리마다 (분류값이 없는 ETC는 건너뜀)
     → collectCategory()
          반복
          ① budget.checkBeforeRequest()  → 100 넘으면 RUN_CREDIT_EXHAUSTED, 20 넘으면 CATEGORY_CREDIT_EXHAUSTED
          ② quotaGate.acquire(context)    → 하루 한도면 DAILY_CREDIT_EXHAUSTED (15분 한도는 기다린 뒤 다시)
          ③ budget.use() 후 newsDataClient.fetchNews(query, page)
             ├ 429 → waiter.waitFor(15분) 뒤 같은 page로 다시
             ├ 401, 403 → ACCESS_DENIED
             └ 그 밖의 오류 (5xx, 타임아웃, 422) → REQUEST_FAILED
          ④ next_page가 없으면 NO_NEXT_PAGE, 있으면 page를 바꿔 반복
     → 카테고리 결과를 로그로 남긴다
     → 멈춘 이유가 회차를 끝내는 것(stopsRun)이면 남은 카테고리를 받지 않는다
→ 마지막 결과가 ACCESS_DENIED면 NEWSDATA_UNAUTHORIZED_EXCEPTION을 던진다
     → CollectService가 collect_log를 FAILED로 남긴다
→ 그 밖에는 CollectResult(0, 0, 0) (저장은 다음 이슈)
```

## 핵심 메서드

### `NewsDataStopReason.fromError(errorCode)`

- 하는 일: 호출 오류를 멈춘 이유로 바꾼다. 429는 빈 값(멈추지 않고 기다림)이다.
- 왜: 429는 기다리면 풀린다. 401, 403은 키 문제라 다른 카테고리도 똑같이 실패하므로 회차를 끝낸다. 그 밖의 오류는 그 카테고리 조건 문제일 수 있어 다음 카테고리는 받는다.

```java
case NEWSDATA_RATE_LIMITED_EXCEPTION -> Optional.empty();
case NEWSDATA_UNAUTHORIZED_EXCEPTION, NEWSDATA_FORBIDDEN_EXCEPTION -> Optional.of(ACCESS_DENIED);
default -> Optional.of(REQUEST_FAILED);
```

### `NewsDataCollector.collectCategory()`

- 하는 일: 한 카테고리의 페이지를 크레딧과 한도를 확인하며 넘긴다.
- 왜: 크레딧은 요청을 보내기 직전에 센다. 오류가 나도 보낸 요청은 크레딧을 쓰기 때문이다. 그래서 429를 다시 요청해도 카테고리 20크레딧 안에서 끝난다.

```java
budget.use();
try {
    response = newsDataClient.fetchNews(query, page);
} catch (BusinessException e) {
    Optional<NewsDataStopReason> errorStop = NewsDataStopReason.fromError(e.getErrorCode());
    if (errorStop.isPresent()) return result(category, budget, fetched, errorStop.get());
    waiter.waitFor(Duration.ofMinutes(15));
    continue;
}
```

### `NewsDataFetchWindow.fromDate(lastSuccessStartedAt)`

- 하는 일: 지난 성공 회차 시작 시각에서 12시간과 여유 1시간을 뺀다. 기록이 없으면 지금에서 24시간 전이다.
- 왜: (작성자가 채우기)

```java
return lastSuccessStartedAt
        .map(localDateTime -> localDateTime.minus(DELAY).minus(MARGIN))
        .orElseGet(() -> LocalDateTime.now(clock).minus(FIRST_RUN));
```

### `NewsDataClient.toUtcFromDate()`

- 하는 일: 서울 시각 `fromDate`를 UTC로 바꿔 `yyyy-MM-dd HH:mm:ss`로 보낸다. 서울 17:00은 `from_date=... 08:00:00`이 된다.
- 왜: NewsData.io 명세에서 `from_date`는 UTC다. 우리 코드는 시각을 서울 기준으로 다루므로 보내는 곳에서 한 번만 바꾼다.

## 헷갈리기 쉬운 것

- `queryParamIfPresent("page", Optional.ofNullable(page))`: 값이 있을 때만 쿼리 파라미터를 붙인다. 첫 페이지는 `page`를 보내지 않는다.
- 15분 기다림이 두 곳에 있다. `quotaGate`는 우리가 센 호출 수로 요청 전에 기다리고(`waitUntil`), 수집기는 NewsData.io가 429를 돌려줬을 때 기다린다(`waitFor`).
- `collectCategories()`는 같은 패키지에서만 보인다. 테스트에서 카테고리별 결과를 확인하려는 용도다.
- #106 정리에서 `NewsDataQuotaGate`가 빈이 아니라고 적었는데, 실제로는 `@Component`다. `NewsDataCreditBudget`만 회차마다 새로 만드는 일반 객체다.

## 한계·다음 이슈

- 마지막 성공 회차 시작 시각을 읽는 메서드가 없어 `from_date`는 항상 지금에서 24시간 전이다.
- 403도 `NEWSDATA_UNAUTHORIZED_EXCEPTION`으로 던져서 collect_log의 실패 메시지가 401과 같다.
- 받은 기사는 아직 저장하지 않는다. `collect()`는 `CollectResult(0, 0, 0)`을 돌려준다 (12/11 정제, 중복 거르기, 저장).
- 이미 저장된 기사에 닿으면 멈추는 조건은 article 저장 방식이 정해진 뒤 추가한다.
- 스케줄러 스레드가 1개라 15분을 기다리는 동안 다른 수집도 멈춘다. 현정님, 팀장님과 정한다.
