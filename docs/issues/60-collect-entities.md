# #60 공통 수집 엔티티(Source·Article·CollectLog)와 enum 추가

- 이슈: #60 · 담당: 현정 · 작성일: 2026-12-07

## 한 줄 요약

공통 수집에 쓰는 source·article·collect_log 테이블의 엔티티와 enum 4개를 collect 패키지에 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 엔티티 | `Source` — 이름·주소(유니크)·형식·도메인·실행 시각(cron)·하루 호출 한도·담당 수집기·사용 여부 |
| 엔티티 | `Article` — 출처 id·guid·제목·요약·원문 링크·발행 시각, `(source_id, guid)` 유니크 |
| 엔티티 | `CollectLog` — 출처 id·상태·실행 방식·API 호출 수·시작/종료 시각·저장/중복/버린 건수·실패 원인 |
| enum | `SourceFormat`(RSS_2_0, ATOM, API) · `SourceDomain`(NEWS, TECH_BLOG, TECH_FEED) |
| enum | `CollectStatus`(RUNNING, SUCCESS, FAILED) · `TriggerType`(SCHEDULED, MANUAL) |

## 확인 결과

- `./gradlew build` 통과 (컴파일 + 테스트 + Spotless)
- 테스트가 서버를 띄울 때 만든 세 테이블을 `SHOW CREATE TABLE`로 확인했다. 칸 이름·타입·길이·NULL 여부가 ERD와 같다.
- `article`에 `uk_article_source_guid (source_id, guid)` 유니크 키가 생겼다.

## 왜 이렇게 했는가

- **출처를 `Source` 객체가 아니라 `Long sourceId`로 둔다.** 수집할 때 글과 기록은 출처 id만 있으면 되고 출처를 함께 읽을 일이 없다. 연관관계를 두면 지연 로딩과 N+1을 신경 써야 해서 필요해질 때 바꾼다.
- **Source에 수집 상태 칸이 없다.** 마지막 시도·성공 시각과 실패 횟수는 collect_log에서 읽을 수 있어서 같은 값을 두 곳에 두지 않는다.
- **CollectLog 생성자는 `RUNNING`으로 시작한다.** 수집을 시작할 때 기록을 만들고 끝날 때 상태를 바꾸는 흐름이라서다. 상태를 바꾸는 메서드는 그 메서드를 쓰는 이슈에서 만든다.
- **엔티티와 enum을 하위 패키지로 나누지 않는다.** CONVENTION 규칙(하위 패키지는 `dto`만)을 따른다.

## ERD와 다른 점

- `source.enabled`는 ERD에 `BOOLEAN`이지만 DB에는 `bit(1)`로 만들어진다. Hibernate가 MySQL에서 `boolean`을 `bit`로 만들기 때문이고 동작은 같다.
- ERD의 기본값(`enabled` TRUE, 건수 칸 0)은 DB 기본값으로 들어가지 않는다. 생성자에서 `enabled = true`로 두고 건수는 `int`라 0으로 시작해서 코드로 저장할 때 결과가 같다.

## 한계·다음 이슈

- Repository와 저장 테스트는 없다. 그 기능을 쓰는 이슈에서 만든다.
- 목록 조회 인덱스 `(source_id, published_at, id)`와 수집 기록 인덱스 `(source_id, started_at)`는 그 조회를 만드는 이슈에서 넣는다.
