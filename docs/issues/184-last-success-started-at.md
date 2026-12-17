# #184 collectorKey로 마지막 성공 수집 시작 시각 조회

- 이슈: #184 · 담당: 현정 · 작성일: 2026-12-17

## 한 줄 요약

`collectorKey`를 넘기면 그 출처가 마지막으로 성공한 수집의 시작 시각을 돌려주는 메서드를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| CollectLogService (새 클래스) | `findLastSuccessStartedAt()`을 만들었다. |
| SourceRepository | `findByCollectorKey()`를 추가했다. |
| CollectLogRepository | 출처와 상태로 최신 기록 1건을 찾는 메서드를 추가했다. |
| Flyway | `collect_log`에 조회용 인덱스를 추가했다. |
| CollectLog | `@Table`에 같은 인덱스를 적었다. |
| CollectLogServiceTest (새 테스트) | 조회 결과 세 가지를 확인한다. |

- Flyway 파일은 `V20261217_1033__add_collect_log_last_success_index.sql`이다.
- 인덱스 이름은 `idx_collect_log_last_success`이고 칸 순서는 `source_id` · `status` · `started_at`이다.

## 흐름

```text
CollectLogService.findLastSuccessStartedAt(collectorKey)
 ① findByCollectorKey(): 출처를 찾음 (없으면 빈 Optional)
 ② findFirstBySourceIdAndStatusOrderByStartedAtDesc():
      그 출처의 SUCCESS 기록 중 started_at이 가장 늦은 1건을 찾음 (없으면 빈 Optional)
 ③ 찾은 기록의 started_at을 돌려줌
```

## 핵심 결정

### 새 CollectLogService에 둔다

`SourceService`와 `CollectService`는 `ApiCollectorRegistry`를 통해 `NewsDataCollector`를 주입받는다.
`NewsDataCollector`가 다시 두 서비스를 주입받으면 순환 참조가 생긴다.
`CollectLogService`는 저장소만 주입받아서 순환 참조가 생기지 않는다.

### 출처를 먼저 찾고 수집 기록을 찾는다

`collect_log`에는 `collectorKey`가 없고 `source_id`만 있다.
그래서 출처를 먼저 찾고 그 id로 기록을 찾는다.

## 다른 사람이 쓰는 법

`CollectLogService`를 주입받아 부른다.

```java
Optional<LocalDateTime> startedAt = collectLogService.findLastSuccessStartedAt("NEWSDATA");
```

- 시각은 서울 기준이다.
- 성공 기록이 없거나 없는 키면 예외 없이 `Optional.empty()`를 돌려준다. 부르는 쪽에서 그때 쓸 기준 시각을 정한다.
- 수집기 안에서 불러도 지금 실행 중인 수집은 빠진다. 실행 중인 기록은 `RUNNING`이기 때문이다.
- `collectorKey`에 `null`을 넘기지 않는다. RSS와 Atom 출처는 모두 키가 `NULL`이라서 여러 건이 조회되고 예외가 난다.

## 헷갈리기 쉬운 것

- 돌려주는 값은 수집이 끝난 시각이 아니라 시작한 시각이다.
- `Optional`을 돌려주는 메서드를 `map()` 안에서 부르면 `Optional` 안에 `Optional`이 들어간다. `flatMap()`은 한 겹으로 돌려준다.
- `CollectLog`의 `@Index`는 인덱스를 만들지 않는다. `ddl-auto`가 `validate`라서 실제 인덱스는 Flyway SQL이 만든다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 562개가 통과했다.

로컬 MySQL에서 최신 성공 기록을 찾는 쿼리를 `EXPLAIN`으로 실행했다.
`collect_log`에는 13건이 있었다.

| 칸 | 인덱스 넣기 전 | 넣은 뒤 |
| --- | --- | --- |
| `type` | `ALL` | `ref` |
| `key` | `NULL` | `idx_collect_log_last_success` |
| `rows` | 13 | 1 |
| `Extra` | `Using where; Using filesort` | `Backward index scan` |

넣기 전에는 모든 행을 읽고 따로 정렬했다.
넣은 뒤에는 인덱스에서 맞는 구간을 찾아 맨 끝 1건을 읽는다.

## 한계·다음 이슈

- `NewsDataCollector`의 `from_date`와 뉴스 목록의 실시간 기준선에는 아직 연결하지 않았다. 태민님이 호출 코드를 넣는다.
- NewsData.io 출처는 #187에서 꺼 둔 상태로 등록했다. 켜고 수집에 성공하기 전까지는 `NEWSDATA`로 부르면 빈 값이 나온다.
