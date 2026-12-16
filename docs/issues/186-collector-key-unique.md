# #186 출처 등록에서 collectorKey 중복 막기

- 이슈: #186 · 담당: 현정 · 작성일: 2026-12-16

## 한 줄 요약

같은 `collectorKey`를 가진 출처가 두 개 저장되지 않게 등록 API와 DB에서 막았다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| Flyway | `V20261216_1606__add_source_collector_key_unique.sql`로 `source.collector_key`에 유니크 키를 추가했다. |
| Source | `@Table`에 `uk_source_collector_key`를 적었다. |
| SourceRepository | `existsByCollectorKey()`를 추가했다. |
| SourceService | `createSource()`에 `collectorKey` 중복 처리를 넣었다. |
| ErrorCode | `SOURCE_COLLECTOR_KEY_DUPLICATED_EXCEPTION`(409)을 추가했다. |
| SourceAdminControllerDocs | Swagger 설명에 새 409를 적었다. |

## 흐름

```text
SourceService.createSource()
 ① validateFormatFields(): 형식에 맞는 칸인지 (틀리면 400)
 ② existsByUrl(): 같은 URL이 있으면 409
 ③ existsByCollectorKey(): collectorKey가 있고 같은 키가 있으면 409
 ④ saveAndFlush(): DB 유니크 키가 막으면
      uk_source_url → URL 중복 409
      uk_source_collector_key → collectorKey 중복 409
      그 밖의 DB 오류 → 그대로 던짐
 → 201
```

## 핵심 결정

### 저장 전 검사와 DB 유니크 키를 함께 쓴다

저장 전 검사와 저장 사이에 다른 요청이 끼어들 수 있다.
그래서 DB 유니크 키로 한 번 더 막는다.

### DB가 막은 중복도 무엇이 겹쳤는지 구분한다

출처 등록은 개발자가 쓰므로 무엇이 겹쳤는지 정확히 알려 준다.
공통 처리에 맡기면 URL 중복과 `collectorKey` 중복이 모두 `DATA_CONFLICT_EXCEPTION`으로 나온다.
그래서 걸린 유니크 키의 이름을 보고 각각의 409로 바꾼다.

## 헷갈리기 쉬운 것

- RSS와 Atom 출처는 `collectorKey`가 `NULL`이다. MySQL 유니크 키는 `NULL`을 여러 개 허용하므로 여러 개 등록할 수 있다.
- `existsByCollectorKey(null)`은 키가 없는 출처를 찾는다. 그래서 `collectorKey`가 있을 때만 부른다.
- `SourceService`의 유니크 키 이름 상수는 Flyway SQL에 적은 이름과 같아야 한다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 560개가 통과했다.

로컬 서버에서 ADMIN 토큰으로 확인했다.

| 확인 | 결과 |
| --- | --- |
| `NEWSDATA` 키로 API 출처 등록 | 201 |
| 같은 키로 URL만 다른 API 출처 등록 | 409 `SOURCE_COLLECTOR_KEY_DUPLICATED_EXCEPTION` |
| URL이 다른 RSS 출처 두 개 등록 | 둘 다 201 |
| 같은 키를 SQL로 직접 넣기 | `uk_source_collector_key`가 막음 |

확인한 뒤 테스트 출처를 로컬 DB에서 지웠다.

## 한계·다음 이슈

- 같은 `collectorKey`를 가진 출처가 이미 두 개 있는 DB에서는 이 Flyway SQL이 실패한다. 중복 출처를 하나만 남기고 `flyway_schema_history`에 남은 실패 기록(`success = 0`)을 지운 뒤 다시 실행한다.
- #187에서 초기 출처를 넣으면 `NEWSDATA` 키를 쓰는 등록 테스트를 고쳐야 한다.
- #184에서 `collectorKey`로 출처를 찾아 마지막 성공 수집 시작 시각을 조회한다.
