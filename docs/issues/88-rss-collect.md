# #88 RSS 출처 하나 수집하고 수집 기록 남기기

- 이슈: #88 · 담당: 현정 · 작성일: 2026-12-09

## 한 줄 요약

출처 id 하나를 받아 RSS·Atom 피드를 읽고 요약을 정리해 article에 저장하고 collect_log에 RUNNING에서 SUCCESS나 FAILED로 기록을 남기는 CollectService를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 옮긴 것 | collect enum 4개를 `collect/entity`에서 `collect/enums`로 (따로 커밋) |
| 바뀐 것 | `Source` · 요약 길이 칸 `summaryMaxLength` 추가 |
| 바뀐 것 | `CollectLog` · `succeed()` · `fail()` 추가 · `errorMessage` 칸 길이 500 → 255 |
| 바뀐 것 | `ErrorCode` · `SOURCE_NOT_FOUND_EXCEPTION` · `SOURCE_DISABLED_EXCEPTION` 추가 |
| 새 클래스 | `SummaryCleaner` · 피드 요약 정리 |
| 새 클래스 | `RssCollector` · 피드를 읽어 글마다 저장 |
| 새 클래스 | `CollectService` · 출처 하나 수집과 수집 기록 |
| 새 인터페이스 | `ArticleRepository` · `SourceRepository` · `CollectLogRepository` |
| 테스트 | `SummaryCleanerTest` 8개 · `CollectServiceTest` 8개 |

## 흐름

```
CollectService.collect(sourceId, triggerType)
  ① 출처가 없으면 SOURCE_NOT_FOUND_EXCEPTION (기록 없음)
  ② 꺼진 출처면 SOURCE_DISABLED_EXCEPTION (기록 없음)
  ③ API 출처면 UnsupportedOperationException (기록 없음 · #68에서 붙임)
  ④ collect_log에 RUNNING 저장
  ⑤ RssCollector.collect(source)
       RssReader.read() → 이미 저장된 guid 한 번에 조회
       → 글마다: 중복이면 건너뜀 · 요약 정리 · 버릴 글이면 건너뜀 · save
  ⑥ 성공하면 succeed() · 실패하면 fail()
  ⑦ collect_log 다시 저장 (SUCCESS나 FAILED)
```

## 핵심 메서드

### `SummaryCleaner.clean(html, maxLength)`

- 하는 일: HTML 태그를 지우고 엔티티를 글자로 바꾸고 WordPress 출처 안내 문장을 지운 뒤 길이가 넘으면 잘라 "…"을 붙인다.
- `maxLength`가 NULL이면 줄이지 않는다.
- 다만 칸 길이 1000자는 넘지 않게 자른다.
- 정리한 뒤 비었거나 "…"만 남으면 null을 돌려준다.
- 길이는 `codePointCount()`로 센다. 이모지가 반으로 잘리지 않게 하려는 것이다.

### `RssCollector.collect(source)`

- 하는 일: 피드를 읽고 글마다 따로 저장하고 저장 · 중복 · 버린 수를 `CollectResult`로 돌려준다.
- 이미 저장된 guid는 `findSavedGuids()`로 한 번에 조회한다.
- `@Transactional`을 붙이지 않았다.
- 글 하나의 저장이 실패해도 앞에서 저장한 글이 함께 취소되지 않게 하려는 것이다.

```java
try {
    articleRepository.save(toArticle(source.getId(), item, summary));
    saved++;
} catch (DataIntegrityViolationException e) {
    duplicate++;
}
```

### `CollectService.collect(sourceId, triggerType)`

- 하는 일: 거절할 출처를 먼저 걸러내고 RUNNING 기록 뒤 수집해서 SUCCESS나 FAILED로 바꿔 저장한다.
- 형식별 수집기는 `switch` 식으로 고른다. enum 값을 빠뜨리면 컴파일 에러가 난다.
- 수집 중 예외는 바깥으로 던지지 않고 FAILED 기록으로 바꾼다.

```java
} catch (BusinessException e) {
    log.warn("수집 실패 sourceId={}", sourceId, e);
    collectLog.fail(e.getErrorCode().getMessage(), LocalDateTime.now(SEOUL));
} catch (RuntimeException e) {
    log.warn("수집 실패 sourceId={}", sourceId, e);
    collectLog.fail(e.getClass().getSimpleName(), LocalDateTime.now(SEOUL));
}
```

## 다른 사람이 쓰는 법

- `collectService.collect(sourceId, TriggerType.SCHEDULED)`를 부르면 수집하고 저장된 `CollectLog`를 돌려준다.
- 수집이 실패해도 예외가 나오지 않는다. 돌려받은 `CollectLog`의 상태가 FAILED다.
- 없는 출처 · 꺼진 출처는 `BusinessException`이 나온다. 관리자 API에서는 404 · 400 응답이 된다.
- `collect()`를 부르는 쪽에 `@Transactional`을 붙이지 않는다. 붙이면 글마다 따로 저장하는 동작이 깨진다.
- `Source` 생성자 끝에 `Integer summaryMaxLength` 매개변수가 하나 늘었다. 기본값은 `Source.DEFAULT_SUMMARY_MAX_LENGTH`(150)다.

## 헷갈리기 쉬운 것

**error_message에 담는 값**
- `BusinessException`이면 ErrorCode 문장을 담는다. (예: "피드를 읽지 못했습니다.")
- 그 밖의 예외면 예외 이름만 담는다. (예: `NullPointerException`)
- 예외 메시지 전체를 담지 않는 이유는 DB 예외 메시지에 SQL 전체가 들어가기 때문이다. 실제로 870자가 나왔다.
- 자세한 원인은 `log.warn()`으로 남긴 서버 로그에서 본다.
- 그래서 칸 길이를 500에서 255로 줄였다.

**같은 guid가 한 번에 두 개 들어올 때**
- 미리 조회한 guid 목록에는 없지만 같은 피드 안에 같은 guid가 두 번 있으면 두 번째 save에서 유니크 제약에 걸린다.
- 동시에 같은 출처를 수집할 때도 같은 일이 생긴다.
- 이 경우 `DataIntegrityViolationException`을 잡아 중복으로 센다.

**발행 시각이 없는 글**
- 발행 시각이 없으면 수집한 서울 시각을 넣는다.
- 실제 피드 12곳에서는 발행 시각이 없는 글이 없었다.

## 확인 결과

- `./gradlew build`가 통과했다.
- `SummaryCleanerTest` 8개는 우아한형제들 · 이투데이 · GeekNews의 실제 요약으로 확인한다.
- `CollectServiceTest` 8개는 실제 DB에 `RssReader`만 가짜로 두고 수집 흐름 · 다시 수집 · 동시 수집 · 피드 실패 · 코드 실수 · 없는 출처 · 꺼진 출처 · API 출처를 확인한다.
- 실제 피드 12곳을 `CollectService`로 두 번씩 수집했다. (2026-12-09 · 임시 테스트로 돌리고 지움)

| 출처 | 상태 | 저장 | 중복 | 버림 | 두 번째 수집 |
| --- | --- | --- | --- | --- | --- |
| 토스 | SUCCESS | 20 | 0 | 0 | 중복 20 |
| 우아한형제들 | SUCCESS | 10 | 0 | 0 | 중복 10 |
| LY | SUCCESS | 50 | 0 | 0 | 중복 50 |
| 뱅크샐러드 | SUCCESS | 78 | 0 | 0 | 중복 78 |
| 카카오 | SUCCESS | 10 | 0 | 0 | 중복 10 |
| 인프랩 | SUCCESS | 36 | 0 | 15 | 중복 36 · 버림 15 |
| 카카오페이 | SUCCESS | 20 | 0 | 0 | 중복 20 |
| 올리브영 | SUCCESS | 210 | 0 | 0 | 중복 210 |
| 버즈빌 | SUCCESS | 50 | 0 | 0 | 중복 50 |
| GeekNews | SUCCESS | 20 | 0 | 0 | 중복 20 |
| TechCrunch | SUCCESS | 20 | 0 | 0 | 중복 20 |
| 이투데이 | SUCCESS | 214 | 25 | 2 | 중복 239 · 버림 2 |

- 이투데이 첫 수집의 중복 25개는 피드 하나 안에 guid가 같은 글이 25개 있어서 생겼다.
- 이투데이 버림 2개는 요약이 빈 글이다.
- TechCrunch는 요약을 줄이지 않아서 가장 긴 요약이 245자였다.
- 저장된 요약 중 HTML 태그 · `&amp;` 같은 엔티티 · WordPress 출처 안내 문장이 남은 글은 없었다.

## 한계·다음 이슈

- 인프랩 글 15개는 피드 요약이 "…" 한 글자뿐이라 버려진다.
  - 이 글들도 피드에 본문(`content:encoded`)은 있다.
  - 요약이 비면 본문으로 다시 정리하는 일은 `RssReader`와 `FeedItem`을 고쳐야 해서 따로 이슈로 한다.
- API 출처 수집은 #68에서 `switch`의 `case API`를 바꿔 붙인다.
- 주기마다 수집하는 스케줄러와 관리자 수동 수집 API는 아직 없다.
- 수집이 끝났다는 이벤트는 아직 발행하지 않는다. 뉴스 처리(#92 다음 이슈)가 붙을 때 정한다.
- 서버가 수집 도중 꺼지면 collect_log가 RUNNING으로 남는다. 정리하는 방법은 스케줄러를 붙일 때 정한다.
