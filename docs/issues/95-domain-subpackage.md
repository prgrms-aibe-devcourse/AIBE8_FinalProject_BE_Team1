# #95 도메인 패키지를 controller · service · repository · entity · dto 하위 패키지로 나누기

- 이슈: #95 · 담당: 영서 · 작성일: 2026-12-09

## 한 줄 요약

도메인 패키지 하나에 모여 있던 파일을 종류별 하위 패키지로 옮겼다. 동작은 바꾸지 않았다.

## 한 일

| 하위 패키지 | 옮긴 파일 |
| --- | --- |
| `controller` | `AuthController(Docs)` · `MemberController(Docs)` · `HnItemController(Docs)` |
| `service` | `AuthService` · `MemberService` · `KeywordService` · `KeywordMatcher` · `HnItemService` · `NewsArticleService` · `NewsFeed` |
| `repository` | member 1개 · keyword 2개 · news 4개 · techfeed 1개 |
| `entity` | 엔티티와 enum (member · keyword · news · techfeed · collect) |
| `dto/request` | member `~Request` 7개 |
| `dto/response` | member `~Response` 3개 · `HnItemResponse` |
| `dto` 바로 아래 | `LoginResult` · `KeywordSeed` · `KeywordMatchResult` · `CollectedHnItem` · `HnItemSaveResult` · `CollectResult` |
| `mapper` | `MemberMapper` · `HnItemMapper` |
| `scheduler` | `MemberCleanupScheduler` · `KeywordInitializer` · `KeywordSeeds` |
| `validation` | `PasswordRule` · `BannedNicknameChecker` |

- `collect/api`, `collect/rss`는 그대로 두었다.
- #93이 먼저 병합되어 dev를 받아 합쳤다. #93에서 생긴 `NewsArticleService`와 `NewsFeed`(뉴스로 만들지·카테고리를 정하는 enum, 서비스만 씀)는 `news/service`로 옮겼다.
- `techfeed/HnItemApi`를 규칙에 맞게 `HnItemControllerDocs`로 이름을 바꿨다.
- `Keyword.normalize()`를 `public`으로 바꿨다. `KeywordService`가 쓰는데 이제 다른 패키지라서 같은 패키지 접근으로는 안 보인다.
- 테스트도 시험하는 클래스 위치로 옮겼다. MockMvc로 API를 부르는 테스트는 `controller`에 두었다.
- `docs/CONVENTION.md` 「패키지 구조」와 `CLAUDE.md` 「구조」를 새 규칙으로 고쳤다.

## 다른 사람이 쓰는 법

- import 경로가 바뀌었다. IntelliJ에서 빨간 줄이 뜨면 `Optimize Imports`(⌃⌥O)로 다시 잡는다.
  - 예: `com.readme.domain.member.Member` → `com.readme.domain.member.entity.Member`
  - 예: `com.readme.domain.news.Category` → `com.readme.domain.news.entity.Category`
- 작업 중인 브랜치는 dev를 받은 뒤 옮겨진 위치에 맞춰 새 파일을 둔다. 새 파일 위치는 CONVENTION 「패키지 구조」 표를 따른다.

## 헷갈리기 쉬운 것

**import가 늘어난 이유**
- 같은 패키지 안의 클래스는 import 없이 쓸 수 있다.
- 서비스와 엔티티가 다른 패키지로 갈라져서 서로 import해야 한다.

**`KeywordSeeds`를 `scheduler`에 둔 이유**
- 앱 시작 때 넣을 키워드 목록이고, `KeywordInitializer`만 쓴다.
- 같은 패키지에서만 보이는 클래스라 테스트(`KeywordSeedTest`)도 `scheduler`에 두었다.

## 확인 결과

- `./gradlew build`가 통과했다. 전체 테스트 179개 중 실패는 0개다. (#93 병합 뒤)
- 로컬 DB로 돌리면 dev 원본에서도 Spring 컨텍스트 테스트가 모두 실패한다.
  - 로컬 keyword 테이블에 예전 `word` 칸이 NOT NULL로 남아 있어서다. (#83 정리에 적힌 것과 같은 원인)
  - 그래서 빈 MySQL 8.4 컨테이너를 3307 포트에 띄워 `SPRING_DATASOURCE_URL`만 바꿔 돌렸다.

## 한계·다음 이슈

- #68은 수집 실행 파일을 `collect/run`에 두기로 했었다. 새 규칙과 어떻게 맞출지 담당자(현정)와 정한다.
