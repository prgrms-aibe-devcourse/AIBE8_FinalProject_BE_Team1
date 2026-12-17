# #209 출처 등록에서 이름(name) 중복 막기

- 이슈: #209 · 담당: 현정 · 작성일: 2026-12-17

## 한 줄 요약

같은 이름을 가진 출처가 두 개 저장되지 않게 등록 API와 DB에서 막았다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| Flyway | `V20261217_2331__add_source_name_unique.sql`로 `source.name`에 유니크 키를 추가했다. |
| Source | `@Table`에 `uk_source_name`을 적었다. |
| SourceRepository | `existsByName()`을 추가했다. |
| SourceMapper | 이름도 앞뒤 공백을 지우고 저장한다. |
| SourceService | `createSource()`에 이름 중복 처리를 넣었다. |
| ErrorCode | `SOURCE_NAME_DUPLICATED_EXCEPTION`(409)을 추가했다. |
| SourceAdminControllerDocs | Swagger 설명에 새 409를 적었다. |

## 흐름

```text
SourceService.createSource()
 ① validateFormatFields(): 형식에 맞는 칸인지 (틀리면 400)
 ② existsByUrl(): 같은 URL이 있으면 409
 ③ existsByName(): 앞뒤 공백을 지운 이름이 이미 있으면 409
 ④ existsByCollectorKey(): collectorKey가 있고 같은 키가 있으면 409
 ⑤ saveAndFlush(): DB 유니크 키가 막으면
      uk_source_url → URL 중복 409
      uk_source_name → 이름 중복 409
      uk_source_collector_key → collectorKey 중복 409
      그 밖의 DB 오류 → 그대로 던짐
 → 201
```

## 핵심 결정

### 이름 하나에 출처를 하나만 둔다

#203은 이름으로 출처 id 하나를 찾는다.
이름이 같은 출처가 둘이면 다른 출처의 id가 나가서 다른 출처의 글이 지워질 수 있다.

### 이름의 앞뒤 공백을 지우고 저장한다

MySQL은 `GeekNews`와 끝에 공백이 붙은 `GeekNews `를 다른 값으로 본다.
그래서 URL처럼 앞뒤 공백을 지운 뒤 검사하고 저장한다.

## 헷갈리기 쉬운 것

- `source` 테이블의 정렬 규칙은 `utf8mb4_0900_ai_ci`라서 대소문자를 구분하지 않는다. `GeekNews`가 있으면 `geeknews`도 등록할 수 없다.
- SQL로 직접 넣을 때는 공백을 지우지 않는다. 공백이 붙은 이름은 다른 이름으로 저장된다.
- 테스트에서 출처를 두 개 이상 저장할 때는 이름을 서로 다르게 적어야 한다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 587개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 같은 이름으로 URL만 다른 출처 등록 | 테스트 | 409 `SOURCE_NAME_DUPLICATED_EXCEPTION` |
| 앞뒤 공백만 다른 이름 등록 | 테스트 | 같은 409 |
| 저장 전 검사를 통과한 중복 | 테스트 | DB가 막고 같은 409 |
| `GeekNews`를 SQL로 직접 넣기 | 로컬 DB | `uk_source_name`이 막음 |
| `geeknews`를 SQL로 직접 넣기 | 로컬 DB | `uk_source_name`이 막음 |

## 한계·다음 이슈

- 같은 이름을 가진 출처가 이미 두 개 있는 DB에서는 이 Flyway SQL이 실패한다. 중복 출처를 하나만 남기고 `flyway_schema_history`에 남은 실패 기록(`success = 0`)을 지운 뒤 다시 실행한다.
- #203에서 이름으로 출처 id를 찾는 메서드를 만든다.
