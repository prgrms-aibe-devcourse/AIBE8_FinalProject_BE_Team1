# #130 키워드 구독과 해제 API (1인 10개 제한 동시성)

- 이슈: #130 · 담당: 태민 · 작성일: 2026-12-14

## 한 줄 요약

키워드 파일의 단어를 구독하고 해제하는 API를 만들었다. 1인 10개 제한은 회원별 구독 수 행을 조건부 UPDATE로 올려서 지킨다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/keywords`: 키워드 파일. 카테고리 enum 순서로 주고, 카테고리 안의 단어는 가나다순이다. 로그인하지 않아도 된다 |
| API | `GET /api/subscriptions`: 내 구독 목록과 한도(`limit`) |
| API | `POST /api/subscriptions`: 구독. 새로 구독하면 201, 이미 구독했으면 200, 10개 초과면 409, 목록에 없는 단어면 404 |
| API | `DELETE /api/subscriptions/{keywordId}`: 구독 해제. 구독하지 않은 키워드여도 204 |
| 새 테이블 | `subscription_count(member_id PK, subscribed_count)`: 회원별 구독 수 |
| 마이그레이션 | `db/migration/V20261214_1110__create_subscription_count.sql`: subscription_count 테이블을 만든다. member FK는 걸지 않는다 (다른 도메인 id라 `subscription.member_id`와 같이 값만 둔다) |
| 새 클래스 | `SubscriptionService`: 구독, 해제, 내 구독 목록 |
| 새 클래스 | `KeywordMapper`: Keyword를 응답 DTO로 바꾼다 (MapStruct) |
| 바뀐 것 | `KeywordService.loadMatcher()`: 매처를 만들 때 키워드 파일 응답도 같이 만들어 메모리에 둔다 |
| 바뀐 것 | `KeywordRepository.findByWord()`: 대표 단어나 별칭으로 키워드를 찾는다 |
| 바뀐 것 | `ErrorCode`: `KEYWORD_NOT_FOUND_EXCEPTION`(404), `SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION`(409) |
| 바뀐 것 | `build.gradle`: MapStruct 1.6.3 (`mapstruct`, `mapstruct-processor`, `lombok-mapstruct-binding`) |

이슈의 "단어마다 내가 구독했는지 표시"는 API 두 개로 나눴다. 키워드 파일은 모두에게 같아서 메모리에서 바로 준다. 프론트는 내 구독 목록의 `keywordId`로 브레이크포인트를 찍는다.

## 흐름

```
POST /api/subscriptions {"word": " 클로드 "}
→ SubscriptionController.subscribe()
→ SubscriptionService.subscribe()   (트랜잭션 없이 시작)
     ① Keyword.normalize(word)로 공백을 지우고 소문자로 바꾼다
     ② keywordRepository.findByWord(): 대표 단어나 별칭으로 찾는다
        (없으면 KEYWORD_NOT_FOUND_EXCEPTION → 404)
     ③ 이미 구독했으면 created=false로 바로 돌려준다 → 200
     ④ transactionTemplate으로 새 트랜잭션을 연다
          - createIfAbsent(): 구독 수 행이 없으면 0으로 만든다
          - increaseIfUnderLimit(): count < 10일 때만 +1
            (바뀐 행이 0이면 SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION → 409, 롤백)
          - subscription 행을 저장한다
     ⑤ 같은 단어를 동시에 눌러 유니크 제약에 걸리면,
        이미 구독돼 있는지 다시 보고 created=false로 돌려준다 → 200
→ 201 {"keywordId": 1, "word": "클로드"}

DELETE /api/subscriptions/{keywordId}
→ SubscriptionService.unsubscribe()   (@Transactional)
     ① subscription 행을 지운다
     ② 지운 행이 1개일 때만 구독 수를 -1 한다
→ 204 (구독하지 않은 키워드여도 204)
```

## 핵심 메서드

### `SubscriptionCountRepository.increaseIfUnderLimit()`

- 하는 일: 회원의 구독 수가 10 미만일 때만 1 올리고, 바뀐 행 수를 돌려준다.
- 왜: 조건 확인과 증가가 한 문장이라 동시에 요청이 와도 11개가 되지 않는다. 락이 걸리는 범위는 회원 한 명의 행 하나다. 바뀐 행이 0이면 초과라서 실패 판단도 단순하다 (이슈 댓글의 설계 결정 C안).

```java
update SubscriptionCount c
set c.subscribedCount = c.subscribedCount + 1, c.updatedAt = :now
where c.memberId = :memberId and c.subscribedCount < :limit
```

### `SubscriptionService.subscribe()`

- 하는 일: 증가와 저장을 한 트랜잭션으로 묶는다. 저장이 실패하면 증가도 롤백된다.
- 왜: 메서드는 `Propagation.NOT_SUPPORTED`(트랜잭션 없이 실행)로 두고, 쓰기만 `transactionTemplate`으로 감쌌다. 같은 단어를 동시에 눌러 유니크 제약 예외가 나면 트랜잭션은 이미 롤백돼 있다. 그 바깥에서 새로 조회해야 "이미 구독됨(200)"으로 바꿔 줄 수 있다.

```java
transactionTemplate.executeWithoutResult(status -> {
    subscriptionCountRepository.createIfAbsent(memberId, now);
    if (subscriptionCountRepository.increaseIfUnderLimit(memberId, LIMIT, now) == 0) {
        throw new BusinessException(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
    }
    subscriptionRepository.saveAndFlush(new Subscription(memberId, keyword));
});
```

### `SubscriptionCountRepository.createIfAbsent()`

- 하는 일: 구독 수 행이 없으면 0으로 만들고, 있으면 아무것도 하지 않는다.
- 왜: 처음 구독하는 회원은 올릴 행이 없다. `insert ... on duplicate key update`로 만들면 첫 구독 두 개가 동시에 와도 행이 하나만 생기고 둘 다 성공한다.

```sql
insert into subscription_count (member_id, subscribed_count, created_at, updated_at)
values (:memberId, 0, :now, :now)
on duplicate key update member_id = member_id
```

## 헷갈리기 쉬운 것

- **MapStruct**(인터페이스에 변환 규칙만 적으면 컴파일 때 구현 클래스를 만들어 주는 라이브러리)를 이 저장소에서 처음 썼다. `@Mapper(componentModel = "spring")`를 붙이면 만들어진 구현이 빈으로 등록된다. 이름이 다른 필드는 `@Mapping(target = "keywordId", source = "id")`처럼 적는다.
    - 바꾼 이유: 변환마다 `new SubscriptionItem(...)`을 손으로 쓰는 코드를 줄이려고 했다. 매퍼 선언이 눈에 익어서 코드가 더 간결하게 읽힌다.
    - `MemberMapper`와 `HnItemMapper`는 아직 `@Component` 클래스라서, 저장소 안에 두 방식이 섞여 있다. 하나로 맞출지는 팀에서 정해야 한다.
- **`Propagation.NOT_SUPPORTED`**: 트랜잭션 없이 실행한다. 바깥에 트랜잭션이 있으면 잠시 멈춰 둔다. `SubscriptionService` 클래스에 `@Transactional(readOnly = true)`가 붙어 있어서, `subscribe()`만 이걸로 덮어썼다.

## 한계·다음 이슈

- 직접 쓴 단어로 구독하기 (KEYWORD-P10). 지금은 키워드 파일에 있는 단어만 된다. 응답의 `userAdded`는 항상 `false`다.
- 회원을 완전히 삭제할 때 `subscription`과 `subscription_count` 행을 정리하는 일
- 키워드 파일 응답의 카테고리 표시 이름(`name`). NEWS-01에서 Category 이름을 정한 뒤 추가한다.
- 프론트 브레이크포인트 화면 (FE #78)
- `subscription_count`와 실제 구독 행 수가 어긋나지 않게 하는 건 구독과 해제 코드에만 기대고 있다. 다른 곳에서 subscription 행을 지우면 수가 틀어진다.
