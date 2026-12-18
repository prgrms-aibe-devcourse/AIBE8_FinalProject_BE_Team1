# #55 수집 기록 담당과 패키지 표기 정리

- 이슈: #55 · 담당: 현정 · 작성일: 2026-12-07

## 한 줄 요약

수집 기록(collect_log) 담당을 지웅에서 현정으로 바꾸고, 수집 기록을 collect 패키지에서 관리하도록 문서·주석 표기를 고쳤다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 문서 | `README.md` 「이 서버가 하는 일」 — 수집 기록 줄을 지우고 공통 수집 줄에 수집 기록을 넣음, 패키지 목록에서 `collectlog` 삭제 |
| 문서 | `CONVENTION.md` 「패키지 구조」 — collect 줄을 `Source, Article, CollectLog (source, article, collect_log)`로, collectlog 줄 삭제 |
| 바뀐 것 | `collect/package-info.java` — 설명에 CollectLog 추가 |
| 바뀐 것 | `ErrorCode.java` 구역 주석 — 수집 기록을 현정 구역으로 옮김 |
| 삭제 | `collectlog` 패키지 (`package-info.java` 하나만 있던 빈 패키지) |

## 왜 collect 패키지에 두는가

- CONVENTION 규칙은 "엔티티 하나당 패키지 하나"지만, 다른 엔티티에 딸린 엔티티는 주인 엔티티 패키지에 같이 둔다.
- collect_log는 `source_id`로 출처를 가리키고 출처를 수집할 때만 생기는 기록이라 Source에 딸린 엔티티로 본다.

## 왜 collect_log인가

- ERD에는 `collection_log`로 그렸지만 `collect_log`로 바꾼다. ERD 테이블 이름도 같이 고친다.
- 패키지(`collect`)와 수집 완료 이벤트(`CollectCompletedEvent`)가 모두 `collect`를 쓰므로 수집 관련 이름을 한 단어로 맞춘다.
- Java에서 `Collection`은 List·Set 같은 자료 묶음을 뜻해서 `CollectionLog`는 읽는 사람이 헷갈릴 수 있다.
- 엔티티 이름 `CollectLog`는 기본 이름 규칙으로 `collect_log` 테이블이 되므로 `@Table`을 따로 붙이지 않는다.

## 한계·다음 이슈

- 동작이 바뀌는 코드는 없다. `CollectLog` 엔티티와 enum은 다음 이슈에서 만든다.
- 다음 순서: Article 엔티티 → Source 엔티티와 enum → CollectLog 엔티티와 enum
