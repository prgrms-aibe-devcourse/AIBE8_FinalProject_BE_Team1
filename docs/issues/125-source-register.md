# #125 출처 등록 API

- 이슈: #125 · 담당: 현정 · 작성일: 2026-12-16

## 한 줄 요약

개발자가 ADMIN 토큰으로 `POST /api/admin/sources`를 불러 새 출처를 등록하는 API를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| Flyway | `V20261215_1051__rename_source_url_unique_key.sql`로 `source.url` 유니크 키 이름을 `uk_source_url`로 바꿨다. |
| Source | `@Table`에 `uk_source_url` 제약 이름을 적었다. |
| API | `POST /api/admin/sources`로 출처를 등록하고 201과 새 출처 id를 준다. |
| SourceAdminController · Docs | 등록 주소와 Swagger 설명을 추가했다. |
| SourceCreateRequest | 빈 값과 길이와 숫자 범위를 검사하는 요청 DTO를 추가했다. |
| SourceCreateResponse | 새 출처 id 하나만 담는 응답 record를 추가했다. |
| SourceMapper | URL 앞뒤 공백을 지우는 `toEntity()`와 `toCreateResponse()`를 추가했다. |
| @ValidCron | 6칸 cron인지 검사하는 어노테이션과 검증기를 추가했다. |
| SourceService | `createSource()`에 형식별 칸 검사와 URL 중복 처리를 넣었다. |
| ApiCollectorRegistry | 등록된 수집기 키인지 확인하는 `contains()`를 추가했다. |
| SourceRepository | `existsByUrl()`을 추가했다. |
| ErrorCode | `SOURCE_URL_DUPLICATED_EXCEPTION`(409)을 추가했다. |

## 흐름

```text
POST /api/admin/sources (ADMIN만)
 → SecurityConfig: ADMIN이 아니면 403
 → @Valid: 빈 값 · 길이 · 숫자 범위 · cron 형식 검사 (틀리면 400 + errors)
 → SourceService.createSource()
      ① validateFormatFields(): 형식에 맞는 칸인지 · 등록된 collectorKey인지 (틀리면 400 + errors)
      ② existsByUrl(): 앞뒤 공백을 지운 URL이 이미 있으면 409
      ③ saveAndFlush(): uk_source_url 위반이면 409 · 다른 DB 오류는 그대로 던짐
 → 201 {"sourceId": 새 id}
 → 다음 분에 CollectScheduler가 사용 중 출처를 다시 읽어 수집
```

## 핵심 결정

### 검사 위치

값 하나만 보고 판단할 수 있는 검사는 요청 DTO에서 한다.
여러 값을 함께 보거나 서버 상태를 봐야 하는 검사는 서비스에서 한다.

| 검사 | 위치 |
| --- | --- |
| 빈 값과 길이 | DTO (`@NotBlank` · `@NotNull` · `@Size`) |
| 숫자 범위 | DTO (`summaryMaxLength`는 `@Positive` · `dailyLimit`은 `@PositiveOrZero`) |
| cron 형식 | DTO (`@ValidCron`) |
| 형식에 맞는 칸 | 서비스 |
| 등록된 collectorKey | 서비스 (`ApiCollectorRegistry`) |

### 형식별 칸 검사

| 출처 형식 | 넣으면 안 되는 칸 | 꼭 넣는 칸 |
| --- | --- | --- |
| RSS · Atom | `collectorKey` · `dailyLimit` | 없음 |
| API | `summaryMaxLength` | 등록된 `collectorKey` |

틀린 칸은 새 ErrorCode 없이 `INVALID_INPUT_EXCEPTION`(400)의 `errors`에 모아 한 번에 알려 준다.
RSS와 Atom 출처에 `summaryMaxLength`를 비워 보내면 150을 넣지 않고 비워 둔다.

### URL 중복 처리

서비스가 저장 전에 `existsByUrl()`로 먼저 확인한다.
같은 URL을 동시에 등록해서 사전 확인을 둘 다 통과하면 DB 유니크 키 `uk_source_url`이 막는다.
두 경우 모두 `SOURCE_URL_DUPLICATED_EXCEPTION`(409)으로 응답한다.
`uk_source_url`이 아닌 DB 오류는 기존 공통 처리(`DATA_CONFLICT_EXCEPTION`)를 따른다.

## 다른 사람이 쓰는 법

ADMIN 토큰을 붙여 Swagger나 Postman이나 curl로 부른다.

```json
{
  "name": "우아한형제들 기술블로그",
  "url": "https://techblog.woowahan.com/feed/",
  "format": "RSS_2_0",
  "domain": "TECH_BLOG",
  "collectCron": "0 0 * * * *"
}
```

`collectCron`은 초부터 시작하는 6칸 cron이다.
등록한 출처는 사용 중 상태로 저장되어 다음 분부터 수집 대상이 된다.
수집이 끝나면 `CollectCompletedEvent(sourceId, newArticleIds)`가 오고 받는 쪽은 `SourceService.findSource(sourceId)`로 자기 출처인지 가려낼 수 있다.

## 헷갈리기 쉬운 것

- `saveAndFlush()`는 저장한 뒤 바로 INSERT를 보낸다. 그래서 유니크 키 위반이 그 줄에서 나고 `createSource()` 안의 catch가 잡을 수 있다.
- catch에서 `throw e;`로 다시 던지는 이유는 URL 중복이 아닌 DB 오류를 409로 바꾸지 않기 위해서다.
- `@ValidCron`은 빈 값을 통과시킨다. 빈 값은 `@NotBlank`가 따로 막는다.
- `@ValidCron`은 칸이 6개인지 따로 센다. `CronExpression.isValidExpression()`은 `@hourly` 같은 매크로도 통과시키기 때문이다.
- `summaryMaxLength`가 0 이하이면 `SummaryCleaner`가 예외를 던지고 `dailyLimit`이 음수이면 `QuotaGuard`가 한도 없음으로 본다. 그래서 DTO에서 막는다.
- format과 domain에 없는 값을 보내면 JSON을 읽는 단계에서 실패해서 400 `INVALID_JSON_EXCEPTION`이 나오고 `errors`가 없다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 448개가 통과했다.

로컬 서버에서 ADMIN 토큰으로 우아한형제들 기술블로그 RSS를 등록했다.

| 확인 | 결과 |
| --- | --- |
| 등록 | 201 `{"sourceId":486}` |
| 같은 URL 다시 등록 | 409 `SOURCE_URL_DUPLICATED_EXCEPTION` |
| 토큰 없이 등록 | 401 |
| 다음 분 수집 | `collect_log` SCHEDULED · SUCCESS · 저장 10건 |

확인한 뒤 테스트 출처와 글과 수집 기록과 테스트 회원을 로컬 DB에서 지웠다.

## 한계·다음 이슈

- `0 0 0 31 2 *`처럼 형식은 맞지만 실행 시각이 없는 cron은 막지 않는다. 이런 출처는 등록되어도 수집되지 않는다.
- 출처 목록 조회와 사용 여부 변경 API는 다음 이슈에서 만든다.
- 사용 여부를 끈 출처를 3일 뒤 자동으로 지우는 처리는 따로 정한다.
- 이름으로 출처 id를 찾는 요청은 필요한 모양을 확인한 뒤 그 요청 이슈에서 만든다.
