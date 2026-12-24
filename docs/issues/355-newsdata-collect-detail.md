# #355 NewsData.io 카테고리별 수집 기록 저장과 관리자 조회

- 이슈: #355, 담당: 태민, 작성일: 2026-12-24

## 한 줄 요약

NewsData.io 수집이 카테고리 하나를 끝낼 때마다 결과를 한 줄로 저장하고, 관리자가 최근 50건을 조회한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/admin/news/collect-details`: 카테고리별 수집 기록을 최신순으로 50건까지 준다. ADMIN만 쓸 수 있다 |
| 새 테이블 | `newsdata_collect_detail`: 회차와 카테고리마다 한 줄. `UNIQUE(collect_log_id, category)` |
| 새 클래스 | `NewsDataCollectDetailService`: 기록 저장과 최근 기록 조회 |
| 바뀐 것 | `NewsDataCategoryResult`: 버린 기사를 중복과 제외로 나눠 세는 `duplicateCount()`, `skippedCount()` |
| 바뀐 것 | `NewsDataCollector`: 카테고리가 끝날 때마다 기록을 저장하고, 회차 합계도 위 두 메서드로 센다 |
| 옮긴 것 | news와 keyword의 `~ControllerDocs`를 `controller/docs`에서 `controller` 패키지로. 내용은 그대로이고 커밋이 따로 있다 |
| 옮긴 것 | NewsData.io DTO 5개(`NewsDataArticle`, `NewsDataResponse`, `NewsDataQuery`, `NewsDataCategoryResult`, `NewsDataNewsItem`)를 `news/dto`에서 `news/dto/newsdata`로. 내용은 그대로이고 커밋이 따로 있다 |

## 흐름

저장

```
NewsDataCollector.collectCategories(context)
  → 카테고리 하나를 수집함
  → 결과를 로그로 남김
  → recordDetail(context, result)
       → NewsDataCollectDetailService.record(collectLogId, result)
       저장이 실패하면 경고 로그만 남기고 돌아옴
  → 회차를 멈추는 이유(ACCESS_DENIED, 하루 크레딧 소진 등)면 끝내고, 아니면 다음 카테고리로
```

조회

```
GET /api/admin/news/collect-details
  → SecurityConfig: 비로그인 401, ADMIN이 아니면 403
  → NewsController.getCollectDetails()
  → NewsDataCollectDetailService.getRecentDetails()
  → 200과 최근 기록 (없으면 빈 배열)
```

## 핵심 메서드

### `NewsDataCollector.recordDetail()`

- 하는 일: 카테고리 결과 한 줄을 저장하고, 실패하면 경고 로그만 남긴다.
- 왜: 관찰용 기록 때문에 기사를 못 받으면 안 된다. 회차 끝에 한 번에 저장하면 중간에 예외가 났을 때 앞 카테고리 기록까지 사라져서, 카테고리가 끝날 때마다 저장한다. 회차가 멈추는지 보기 전에 불러서 멈춘 카테고리도 기록에 남는다.

```java
try {
    newsDataCollectDetailService.record(context.collectLogId(), result);
} catch (RuntimeException e) {
    log.warn("NewsData.io 수집 기록 저장 실패: ...", context.collectLogId(), result.category(), e);
}
```

### `NewsDataCategoryResult.duplicateCount()`, `skippedCount()`

- 하는 일: 이유별로 센 버린 기사 수를 중복과 제외 두 숫자로 합친다. 어느 쪽인지는 `NewsDataSkipReason.isDuplicate()`가 정한다.
- 왜: 이유별로 칸을 두면 이유가 늘 때마다 테이블을 고쳐야 한다. 자세한 이유는 카테고리 수집 로그의 `skipped`에서 본다.

```java
return skipped.entrySet().stream()
        .filter(entry -> entry.getKey().isDuplicate() == duplicate)
        .mapToInt(Map.Entry::getValue)
        .sum();
```

## 헷갈리기 쉬운 것

- `collect_log_id`에는 외래 키(다른 테이블의 행을 가리키는 DB 제약)가 없다. collect_log는 collect 도메인의 테이블이라 번호만 저장한다.
- 예외는 `record()` 안이 아니라 부르는 쪽에서 잡는다. `@Transactional` 메서드 안에서 저장 예외를 잡으면, 끝날 때 커밋하다가 예외가 다시 날 수 있다.

## 한계·다음 이슈

- 카테고리를 받는 도중 예상하지 못한 예외가 나면 그 카테고리의 기록은 남지 않는다. 앞에서 끝난 카테고리의 기록은 남는다.
- 오래된 기록을 지우는 정리는 없다.
- 실제 NewsData.io 수집으로는 아직 확인하지 않았다. 배포한 뒤 첫 회차에서 확인한다.
