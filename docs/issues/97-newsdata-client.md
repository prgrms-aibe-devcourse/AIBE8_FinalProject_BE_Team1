# #97 NewsData.io 호출과 카테고리별 요청 조건

- 이슈: #97, 담당: 태민, 작성일: 2026-12-09

## 한 줄 요약

NewsData.io v2(`GET /api/2/news`)를 부르는 클라이언트와 응답 DTO, 카테고리별 요청 조건(분류값과 언어는 yml, 제목 키워드는 DB의 수집 키워드)을 만들었다. 이 셋을 묶어 부르는 수집기(페이지 넘기기, 멈춤 조건)는 다음 이슈에서 만든다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `NewsDataClient.fetchNews()` — `/2/news`에 `category`, `language`, `q_in_title`, `remove_duplicate=1`을 붙여 부르고, 오류 상태 코드를 우리 예외로 바꾼다 |
| 새 설정 | `NewsDataProperties` (`readme.newsdata`) — 언어(`ko`)와 우리 카테고리별 NewsData.io 분류값. ETC는 넣지 않는다 |
| 새 DTO | `NewsDataQuery` — 요청 조건. `of()`가 키워드를 `OR`로 잇고 100자를 넘으면 예외 |
| 새 DTO | `NewsDataResponse`, `NewsDataArticle` — v2 응답. `toSeoulPublishedAt()`이 UTC 발행 시각을 한국 시간으로 바꾼다 |
| 바뀐 것 | `KeywordService.findCollectWords(Category)` — 카테고리의 수집 키워드 `displayWord`만 꺼낸다 |
| 바뀐 것 | news, keyword의 enum(`Block`, `Category`, `NewsFeed`, `KeywordType`)을 `news/enums`, `keyword/enums`로 옮겼다 |
| 바뀐 것 | `ErrorCode` — `NEWSDATA_` 9개 (상태 코드 5개, 발행 시각, 제목 키워드 길이, 설정 누락, ETC 설정) |
| 바뀐 것 | `HackerNewsCollectorTest`에 `@MockitoBean NewsDataClient` 추가 (아래 「헷갈리기 쉬운 것」) |
| 테스트 | `NewsDataClientTest` — 요청 경로와 파라미터 이름, 키 헤더, 응답 변환, 401, 403, 422, 429, 500, 503 |
| 테스트 | `NewsDataArticleTest` — UTC 00시가 09시로, 15시가 다음날 00시로. `+09:00`, null, 오프셋 없는 값은 예외 |
| 테스트 | `NewsDataQueryTest` — OR로 잇기, 띄어쓰기 단어는 따옴표, 100자 통과, 101자 예외 |
| 테스트 | `NewsDataPropertiesTest` — 실제 yml이 카테고리별로 읽힘, 카테고리가 빠지면 시작 실패, ETC가 있으면 시작 실패 |
| 테스트 | `KeywordServiceTest` — 수집 키워드만, id 순서로, 대조용 제외, ETC는 빈 목록 |

## 흐름

```
(다음 이슈의 수집기가 카테고리마다 부른다)
 → NewsDataProperties.newsDataCategoryOf(category)
      비어 있으면(ETC) → 그 카테고리는 건너뜀
 → KeywordService.findCollectWords(category)          예) ["삼성전자", "SK하이닉스", ...]
 → NewsDataQuery.of(분류값, language, 키워드들)        예) "삼성전자 OR SK하이닉스 OR ..."
      100자를 넘으면 → NEWSDATA_TITLE_KEYWORDS_TOO_LONG_EXCEPTION
 → NewsDataClient.fetchNews(query)
      GET https://newsdata.io/api/2/news (헤더 X-ACCESS-KEY)
      401 → NEWSDATA_UNAUTHORIZED, 403 → NEWSDATA_FORBIDDEN, 429 → NEWSDATA_RATE_LIMITED
      5xx, 연결 실패, 응답 형식 오류 → NEWSDATA_UNAVAILABLE, 그 밖의 4xx → NEWSDATA_INVALID_REQUEST
 → NewsDataResponse.results()의 기사마다 toSeoulPublishedAt()
      오프셋이 UTC가 아니면 → NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION
```

앱 시작 때 `NewsDataProperties`가 만들어지면서 ETC를 뺀 카테고리 중 설정이 빠졌거나, ETC가 들어 있으면 시작이 실패한다.

## 핵심 메서드

### `NewsDataQuery.of()`

- 하는 일: 수집 키워드를 `OR`로 잇는다. 띄어쓰기가 있는 단어는 따옴표로 묶는다.
- 왜: `q_in_title`은 기본 최대 100자다. 넘을 때 조용히 자르면 어떤 키워드가 빠졌는지 알 수 없어서 예외로 알린다. "투자 유치"를 그대로 보내면 두 단어를 따로 찾을 수 있어 따옴표로 묶는다.

```java
String titleKeywords = titleWords.stream().map(NewsDataQuery::toTerm).collect(Collectors.joining(OR));
if (titleKeywords.length() > TITLE_KEYWORDS_MAX_LENGTH) {
    throw new BusinessException(ErrorCode.NEWSDATA_TITLE_KEYWORDS_TOO_LONG_EXCEPTION, ...);
}
```

### `NewsDataArticle.toSeoulPublishedAt()`

- 하는 일: `published_at`을 `OffsetDateTime`으로 읽고, UTC가 맞으면 한국 시간 `LocalDateTime`으로 바꾼다.
- 왜: 정책(COLLECT-P16)대로 직접 변환한다. `timezone` 파라미터로 받으면 파라미터가 빠지거나 무시될 때 9시간 어긋난 시각이 에러 없이 저장되어 실시간 기준선과 목록 순서가 틀어진다. 그래서 오프셋을 검사하고 UTC가 아니면 예외로 알린다.

```java
OffsetDateTime utcPublishedAt = OffsetDateTime.parse(publishedAt);
if (!ZoneOffset.UTC.equals(utcPublishedAt.getOffset())) {
    throw invalidPublishedAt();
}
return utcPublishedAt.atZoneSameInstant(SEOUL).toLocalDateTime();
```

### `NewsDataProperties` 생성자

- 하는 일: 설정을 받을 때 ETC가 들어 있거나, ETC를 뺀 카테고리 중 빠진 것이 있으면 예외를 던진다.
- 왜: 카테고리를 새로 추가하고 설정을 빠뜨리면 그 카테고리만 조용히 수집되지 않는다. 앱 시작에서 바로 드러나게 했다.

## 다른 사람이 쓰는 법

- 새 설정 `readme.newsdata` (`application.yml`), 새 환경 변수 `NEWSDATA_API_KEY` (`.env.example`). 로컬에서 NewsData.io를 실제로 부르려면 `.env`에 키를 넣는다.
- 외부 API 클라이언트가 둘이 되면서 `@SpringBootTest` + `@AutoConfigureMockRestServiceServer` 테스트는 다른 클라이언트를 `@MockitoBean`으로 바꿔야 한다 (아래).

## 헷갈리기 쉬운 것

- **`@ConfigurationProperties` record**: yml의 `readme.newsdata` 아래 값을 record 생성자로 받는다. 이 저장소에는 설정 클래스를 자동으로 찾는 `@ConfigurationPropertiesScan`이 없어서 `NewsDataClient`에 `@EnableConfigurationProperties(NewsDataProperties.class)`로 등록했다. 수집기가 생기면 그쪽으로 옮긴다.
- **compact 생성자**: record 선언에 붙는 생성자로, 필드에 값이 들어가기 전에 검사한다. `NewsDataProperties`의 시작 실패 검사가 여기서 일어난다.
- **`MockRestServiceServer`와 클라이언트 여러 개**: `@AutoConfigureMockRestServiceServer`가 주입하는 가짜 서버는 `RestClient.Builder`로 만든 클라이언트가 앱에 하나일 때만 쓸 수 있다. 둘 이상이면 `MockServerRestClientCustomizer has been bound to more than one RestClient` 오류가 난다. 그래서 `HackerNewsCollectorTest`에서 `NewsDataClient`를 가짜로 바꿨다. `NewsDataClientTest`처럼 `@RestClientTest(클라이언트.class)`로 클라이언트 하나만 띄우면 이 문제가 없다.
- **`ApplicationContextRunner`**: 앱 전체를 띄우지 않고 작은 스프링 컨텍스트를 만들어 시작 성공과 실패를 검사한다. `NewsDataPropertiesTest`가 쓴다.

## 한계·다음 이슈

- 운영 프로필에서는 `NEWSDATA_API_KEY`가 비면 시작을 실패시킬지 검토. 지금은 빈 문자열이어도 앱이 뜨고 첫 호출에서 401이 난다
- v2는 기간을 주지 않으면 최근 30일을 찾는다. 멈춤 조건과 `from_date` 사용은 12/10 오후 수집기에서 정한다
- category 값(technology, science, crime, business)은 v2 대시보드 드롭다운으로 아직 확인 전이다. 여러 값을 쉼표로 보내면 OR로 찾는지도 확인이 필요하다
- 실제 NewsData.io를 불러 본 적은 없다. 요청과 응답은 OpenAPI 명세(https://newsdata.io/openapi.json)와 가짜 서버로만 확인했다
- 필요해지면 할 것
  - 상태 코드 오류 응답 로그
  - 응답 없음(타임아웃, 연결)과 응답 형식 오류 로그 구분
  - 429 `Retry-After` 값 전달
  - `NewsDataQuery`의 null과 빈 목록 검사
  - 실제 시드로 제목 키워드 100자를 검사하는 테스트
