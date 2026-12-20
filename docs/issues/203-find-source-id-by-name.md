# #203 출처 이름으로 출처 id 찾기

- 이슈: #203 · 담당: 현정 · 작성일: 2026-12-18

## 한 줄 요약

출처 이름(name)이 같은 출처를 찾아 그 id를 `Optional<Long>`으로 돌려준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| SourceRepository | `findByName()`으로 이름이 같은 출처를 찾는다. |
| SourceService | `findSourceIdByName()`으로 출처 id를 돌려준다. 빈 이름이면 400 예외를 던진다. |
| SourceServiceTest | 켜진·꺼진 출처와 없는 이름과 GeekNews와 빈 이름을 검증한다. |

## 흐름

```text
SourceService.findSourceIdByName(name)
  ├─ null이거나 공백뿐 → INVALID_INPUT_EXCEPTION(400)
  └─ SourceRepository.findByName(name)
       ├─ 있음 → Optional[출처 id] (꺼진 출처도 찾음)
       └─ 없음 → Optional.empty()
```

## 핵심 결정

### 이름이 같은 출처가 없으면 예외 대신 빈 값을 돌려준다

부르는 쪽의 트랜잭션 안에서 예외를 던지면 그 트랜잭션에 롤백 표시가 남는다.
부르는 쪽이 예외를 잡아도 표시가 지워지지 않아서 커밋할 때 `UnexpectedRollbackException`이 난다.
`Optional.empty()`는 예외가 아니라서 롤백 표시가 남지 않는다.

### 빈 이름은 받는 쪽에서 막는다

이름을 변수로 넘기므로 빈 이름이 들어올 수 있다.
다른 사람이 부르는 public 메서드라서 받는 쪽이 인자를 검사한다.
팀 규칙대로 기존 `INVALID_INPUT_EXCEPTION`을 재사용한다.

## 다른 사람이 쓰는 법

`SourceService`를 주입하고 `findSourceIdByName("GeekNews")`를 호출한다.
결과가 비어 있으면 그 이름의 출처가 DB에 없다는 뜻이다.
#209에서 이름 중복을 막았으므로 같은 이름의 출처는 하나뿐이다.

## 헷갈리기 쉬운 것

- `source` 테이블의 정렬 규칙은 `utf8mb4_0900_ai_ci`라서 대소문자를 구분하지 않는다. `geeknews`로 찾아도 GeekNews 출처가 나온다.
- 꺼진 출처(`enabled = false`)도 찾는다. 이름이 맞으면 `enabled`와 상관없이 id를 돌려준다.

## 한계·다음 이슈

- 출처 이름이 바뀌면 부르는 쪽 코드의 이름도 함께 바꿔야 한다.
- #204 출처별 오래된 글 삭제와 #205 출처별 커서 조회가 이 id를 받는다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 638개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 켜진 출처의 이름 | 테스트 | 그 출처의 id |
| 꺼진 출처의 이름 | 테스트 | 그 출처의 id |
| 없는 이름 | 테스트 | `Optional.empty()` |
| `GeekNews` | 테스트(Flyway 초기 데이터) | GeekNews 출처의 id |
| null과 공백뿐인 이름 | 테스트 | `INVALID_INPUT_EXCEPTION` |
