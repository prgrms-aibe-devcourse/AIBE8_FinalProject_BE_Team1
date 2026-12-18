# #83 collect 패키지를 기능별 하위 패키지(api · rss)로 나누기

- 이슈: #83 · 담당: 현정 · 작성일: 2026-12-08

## 한 줄 요약

collect 패키지의 API 수집 파일과 RSS 읽기 파일을 `collect/api`와 `collect/rss`로 옮겼다. 동작은 바꾸지 않았다.

## 한 일

| 위치 | 파일 |
| --- | --- |
| `collect` 루트 | `Source` · `Article` · `CollectLog` · `CollectResult` · enum 4개 |
| `collect/api` | `ApiCollector` · `ApiCollectContext` · `ApiCollectorRegistry` · `QuotaGuard` · `QuotaDecision` · `QuotaStatus` |
| `collect/rss` | `RssReader` · `FeedItem` |

- 테스트도 같은 위치로 옮겼다. (`api/ApiCollectorRegistryTest` · `api/QuotaGuardTest` · `rss/RssReaderTest`)
- `ApiCollector`와 `ApiCollectorRegistryTest`에 루트의 `CollectResult` import를 넣었다.
- `ApiCollectContext`의 "NULL이면 하루 한도 없음" 주석을 record 위로 옮겼다.
  - Spotless가 끝 주석 때문에 괄호를 다음 줄로 내려 읽기 어려웠다.

## 다른 사람이 쓰는 법

- API 수집기를 만들 때 import 경로가 바뀌었다.
  - `com.readme.domain.collect.api.ApiCollector`
  - `com.readme.domain.collect.api.ApiCollectContext`
  - `com.readme.domain.collect.api.QuotaGuard` · `QuotaDecision`
  - `com.readme.domain.collect.CollectResult` (그대로)
- 이 PR 전까지 collect 클래스를 import하는 다른 도메인 코드는 dev에 없었다.

## 헷갈리기 쉬운 것

**루트에 엔티티와 enum을 남긴 이유**
- CONVENTION은 "엔티티·enum처럼 종류별로는 나누지 않는다"고 정했다.
- 루트에 남긴 파일은 종류별로 모은 것이 아니다.
- api와 rss가 함께 쓰는 공통 파일이라 어느 한쪽에 넣지 않았다.

**git mv**
- 파일을 옮길 때 `git mv`를 써서 git이 삭제와 추가가 아니라 이름 변경으로 기록하게 했다.
- 그래서 옮긴 파일의 이전 기록을 `git log --follow`로 이어서 볼 수 있다.

## 확인 결과

- `./gradlew spotlessCheck build --rerun-tasks`가 통과했다. 전체 테스트 161개 중 실패는 0개다.
- 옮긴 테스트 3개(`ApiCollectorRegistryTest` · `QuotaGuardTest` · `RssReaderTest`)도 새 위치에서 통과했다.
- 처음에는 Spring 컨텍스트를 띄우는 테스트가 모두 실패했다.
  - 로컬 keyword 테이블에 예전 `word` 칸이 NOT NULL로 남아 KeywordSeeder가 넣는 값이 거부됐다.
  - PR #80 팀 공유 사항의 SQL로 keyword 관련 테이블 세 개를 지우고 다시 돌려 통과했다.

## 한계·다음 이슈

- RSS 출처 하나를 수집해 저장하는 일은 #88에서 한다.
- 수집 실행 파일(CollectService · 스케줄러 · 관리자 수동 수집 API와 Docs)은 #68부터 `collect/run`에 둔다.
  - 루트에 두면 파일이 다시 많아지고 루트와 `api`가 서로를 참조하게 된다.
  - 참조 방향은 `run` → `api` · `rss` → 루트로 맞춘다.
