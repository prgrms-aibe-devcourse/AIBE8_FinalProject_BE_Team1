# #401 NewsData 수집이 이미 저장된 기사를 만나면 일찍 멈추는 문제

- 이슈: #401, 담당: 태민, 작성일: 2026-12-28

## 한 줄 요약

NewsData.io 수집이 이미 저장된 기사를 만나도 멈추지 않고 다음 페이지를 계속 받는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `NewsDataCollector.collectCategory()`: 저장된 기사를 만나면 `REACHED_SAVED`로 멈추던 규칙을 지웠다 |
| 그대로 둔 것 | 이미 저장된 기사를 `ALREADY_SAVED`(중복)로 세는 코드, 크레딧(API 호출 횟수) 한도, 검색어 |
| 테스트 | `NewsDataCollectorTest`: 4개를 새 동작에 맞게 바꾸고, 모든 페이지가 저장된 기사인 경우를 추가했다 |

## 원인

카테고리는 차례로 받는다. 앞 카테고리가 방금 저장한 기사를 뒤 카테고리가 만나면, 지난 회차에 받은 기사로 착각하고 멈췄다. 보안과 빅테크가 네 회차 모두 1~2페이지에서 멈췄다.

## 흐름

```
NewsDataCollector.collectCategory()
  ① 크레딧 한도 확인
       카테고리 20 → CATEGORY_CREDIT_EXHAUSTED, 회차 100 → RUN_CREDIT_EXHAUSTED
       하루 한도 → DAILY_CREDIT_EXHAUSTED
  ② 한 페이지 요청
       실패 → REQUEST_FAILED 또는 ACCESS_DENIED, 호출 한도 초과(429)면 15분 뒤 다시 요청
  ③ 기사마다 정제, 거르기, 저장
       이미 저장된 기사 → 중복으로 세고 다음 기사로
  ④ 다음 페이지가 없으면 NO_NEXT_PAGE로 끝, 있으면 ①로
```

## 핵심 메서드

### `NewsDataCollector.collectCategory()`

- 하는 일: 다음 페이지가 없거나 한도에 닿거나 요청이 실패할 때까지 한 카테고리를 받는다.
- 왜: 멈춤 규칙은 지난 회차 기사를 다시 받지 않으려고 만들었다. 지금은 `from_date`(받을 시작 시각)가 범위를 정하므로 필요 없다.

```java
if (articleSaver.save(context.sourceId(), article, category)) {
    saved++;
} else {
    skipped.merge(NewsDataSkipReason.ALREADY_SAVED, 1, Integer::sum);
}
```

## 헷갈리기 쉬운 것

- `NewsDataStopReason.REACHED_SAVED`는 이제 새로 기록되지 않지만 지우면 안 된다. 예전 수집 기록에 이 값이 있어서, 지우면 `GET /api/admin/news/collect-details` 조회가 실패한다.

## 한계·다음 이슈

- 실제 효과는 배포 뒤 카테고리별 수집 기록으로 확인한다.
- 저장된 기사만 있는 페이지도 받으므로 크레딧을 전보다 더 쓸 수 있다. 카테고리 20, 회차 100 한도는 그대로다.
- 한 카테고리의 기사가 20크레딧으로 다 받지 못할 만큼 많으면 뒤 페이지는 여전히 빠진다.
