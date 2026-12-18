# #169 구독 9개인 회원이 같은 키워드를 동시에 구독하면 409 대신 200

- 이슈: #169 · 담당: 태민 · 작성일: 2026-12-15

## 한 줄 요약

회원의 구독 수 행을 먼저 잠그고 구독 여부와 한도를 확인하게 바꿔서, 구독 9개인 회원이 같은 단어를 동시에 두 번 눌러도 409가 아니라 "이미 구독됨"(200)을 받는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `SubscriptionService.subscribe()` — 한 트랜잭션 안에서 count 행을 먼저 잠그고 처리 |
| 새 메서드 | `SubscriptionCountRepository.findByMemberIdForUpdate()` — `PESSIMISTIC_WRITE`(SELECT ... FOR UPDATE) |
| 새 메서드 | `SubscriptionCount.isFull()`, `increaseSubscribedCount()` |
| 지운 것 | `SubscriptionCountRepository.increaseIfUnderLimit()`, `subscribe()`의 `NOT_SUPPORTED`, `TransactionTemplate` 실행, `DataIntegrityViolationException` try-catch |
| 테스트 | `SubscriptionServiceTest`에 구독 9개 회원의 같은 단어 동시 요청 경계 테스트 (`@RepeatedTest(20)`) |

## 원인

```
구독 9개, 같은 단어를 동시에 두 번
T1: exists → 없음                 T2: exists → 없음
T1: increaseIfUnderLimit → 9→10   T2: 같은 행 UPDATE에서 T1 커밋까지 기다림
T1: 구독 저장, 커밋
                                  T2: 커밋된 10을 보고 조건(10 미만) 실패 → 0행 → 409
```

- 실제로는 이미 구독된 상태라 T2도 "이미 구독됨" 200이 맞다.

## 흐름

```
POST /api/subscriptions {"word": "..."}
  → SubscriptionService.subscribe()   @Transactional (한 트랜잭션)
       ① createIfAbsent()            count 행이 없으면 0으로 만듦
       ② findByMemberIdForUpdate()   count 행을 잠금. 같은 회원의 다른 요청은 여기서 커밋까지 기다림
       ③ findByWord()                없으면 404 KEYWORD_NOT_FOUND_EXCEPTION
       ④ existsByMemberIdAndKeywordId()  있으면 200 (created = false)
       ⑤ count.isFull(10)            가득 찼으면 409 SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION
       ⑥ 구독 저장, count.increaseSubscribedCount()
  → 201 (created = true), 커밋하면서 잠금 해제
```

## 핵심 메서드

### `SubscriptionService.subscribe()`

- 하는 일: 같은 회원의 구독 요청을 count 행 잠금으로 한 줄로 세운 뒤 구독 여부와 한도를 확인한다.
- 왜 B안(count 행 먼저 잠그기): 두 번째 요청은 첫 요청이 커밋한 뒤에 구독 여부를 보므로 "이미 구독됨"을 정확히 안다. 동시성 처리가 한 트랜잭션에 모여서 `NOT_SUPPORTED`, `TransactionTemplate`, 유니크 예외 try-catch가 필요 없어졌다.
- 고르지 않은 A안: 한도 초과 예외도 잡아서 트랜잭션 밖에서 exists를 다시 확인하는 방법. 고르지 않은 이유: (작성자가 채우기)

```java
subscriptionCountRepository.createIfAbsent(memberId, LocalDateTime.now(SEOUL));
SubscriptionCount count = subscriptionCountRepository.findByMemberIdForUpdate(memberId).orElseThrow();
Keyword keyword = keywordRepository.findByWord(Keyword.normalize(word)).orElseThrow(...);
if (subscriptionRepository.existsByMemberIdAndKeywordId(memberId, keyword.getId())) return ...(false);
if (count.isFull(LIMIT)) throw new BusinessException(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
```

## 구현 중 문제

- 처음에는 `findByWord()`를 잠금 앞에 두었는데 경계 테스트가 그대로 실패했다.
- 원인: MySQL 기본 격리 수준 REPEATABLE READ(트랜잭션의 첫 일반 SELECT 때 스냅샷을 잡고 끝까지 그 스냅샷을 읽음)에서, 잠금 전에 한 키워드 조회가 스냅샷을 잡았다. 잠금을 기다린 뒤의 exists도 그 옛 스냅샷을 읽어서 T1이 커밋한 구독을 보지 못했다.
- 조치: 키워드 조회를 잠금 뒤로 옮겼다. 잠금 쿼리(`FOR UPDATE`)는 최신 커밋 데이터를 읽고, 그 뒤 첫 일반 SELECT에서 스냅샷이 잡혀서 exists가 T1의 구독을 본다.
- 격리 수준을 READ_COMMITTED로 바꾸는 방법은 고르지 않았다. 이유: (작성자가 채우기)

## 대가

- count 행 잠금을 커밋까지 잡는다. 같은 회원의 구독 요청은 차례로 처리된다. 다른 회원끼리는 서로 기다리지 않는다.
- 없는 단어도 count 행 생성과 잠금을 거친다. 응답은 404 그대로다.

## 확인 결과

- 경계 테스트 `아홉_개인_회원이_같은_단어를_동시에_두_번_구독하면_하나는_새로_만들고_하나는_이미_구독됨`을 `@RepeatedTest(20)`으로 20번 반복한다.
  - 고치기 전: 20번 중 20번 실패. 결과가 `["created=true", "SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION"]`
  - 고친 뒤: 20번 모두 통과. 구독 행 10개, `subscribed_count` 10
- `./gradlew spotlessApply build` 통과 (테스트 483개). 기존 구독 테스트(다른 단어 5개 동시, 같은 단어 5번 동시, count 행 없는 회원 동시)도 통과했다.

## 헷갈리기 쉬운 것

- `@Lock(LockModeType.PESSIMISTIC_WRITE)`: Spring Data JPA 쿼리에 붙이면 `SELECT ... FOR UPDATE`로 실행된다. 이 저장소에서 처음 썼다.
- `@RepeatedTest(n)`: 같은 테스트를 n번 따로 실행한다. 회차마다 `@BeforeEach`, `@AfterEach`가 돈다. 동시성 테스트는 한 번에 경쟁이 안 일어날 수 있어서 반복했다.

## 한계·다음 이슈

- 단건 구독 해제(`unsubscribe()`)는 지금 코드(조건부 감소)를 유지했다.
- 구독 행을 여러 개 지우는 경로(회원 완전 삭제, 정리 배치)의 락 규칙은 그 경로를 만들 때 정한다.
