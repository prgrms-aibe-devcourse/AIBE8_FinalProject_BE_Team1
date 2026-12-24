# #323 친구 추가·목록·삭제

- 이슈: #323 · 담당: Luvys99 · 작성일: 2026-12-24

## 한 줄 요약

친구 코드로 수락 없이 바로 친구가 되고, 목록을 보고, 지울 수 있다. 차단하면 친구가 끊긴다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/friends/codes/{friendCode}` — 추가하기 전에 상대 닉네임을 확인한다 |
| API | `POST /api/friends` — 코드로 친구를 추가한다 |
| API | `GET /api/friends` — 내 친구를 최신순으로 본다 |
| API | `DELETE /api/friends/{memberId}` — 친구를 지운다 |
| 새 테이블 | `friend` — 한 쌍에 한 줄. 작은 회원 id를 `low_member_id`에 넣는다 |
| 새 클래스 | `FriendService` — 프로필 확인·추가·목록·삭제 |
| 새 클래스 | `FriendBlockListener` — 차단 이벤트를 듣고 친구를 지운다 |
| 바뀐 것 | `MemberBlockService` — `MemberBlockedEvent` 발행, `existsBlockBetweenForShare()` 추가 |
| 바뀐 것 | `MemberService` — `findByFriendCode()` 추가 |
| 바뀐 것 | `ErrorCode` — `FRIEND_CODE_NOT_FOUND`·`OWN_FRIEND_CODE`·`ALREADY_FRIEND` `_EXCEPTION` 추가 |

## 흐름

```
GET /api/friends/codes/{friendCode} → FriendService.getFriendProfile()
          ① 코드 주인 조회 (없거나 탈퇴했으면 404 FRIEND_CODE_NOT_FOUND_EXCEPTION)
          ② 내 코드인지 확인 (맞으면 400 OWN_FRIEND_CODE_EXCEPTION)
          ③ 차단 관계인지 확인 (맞으면 ①과 같은 404)
          ④ 이미 친구인지 확인 (맞으면 409 ALREADY_FRIEND_EXCEPTION)
     → 200 닉네임

POST /api/friends → FriendService.createFriend()
          ① 위 ①~④를 다시 검사
          ② 차단 줄을 잠그고 한 번 더 확인 (차단했으면 404)
          ③ 없을 때만 저장 (그 사이 친구가 됐으면 409)
     → 201

DELETE /api/friends/{memberId} → 한 줄 삭제 → 204 (친구가 아니어도 204)

POST /api/blocks → MemberBlockService.createBlock()
          ① 차단 저장 ② MemberBlockedEvent 발행
     → FriendBlockListener.handle() → 친구 삭제 (실패하면 차단도 취소)
```

## 핵심 메서드

### `FriendRepository.createIfAbsent()`

- 하는 일: 친구가 아니면 저장하고 1, 이미 친구면 0을 돌려준다
- 왜: DB는 (3, 7)과 (7, 3)을 다른 값으로 본다. 작은 id를 항상 앞에 넣어야 둘이 동시에 서로를 추가해도 unique 키가 한 줄만 남긴다

```sql
insert ignore into friend (low_member_id, high_member_id, created_at, updated_at)
values (least(:memberId, :otherMemberId), greatest(:memberId, :otherMemberId), :now, :now)
```

### `MemberBlockService.existsBlockBetweenForShare()`

- 하는 일: 차단 관계인지 확인하면서, 부른 쪽 트랜잭션이 끝날 때까지 두 사람 사이의 새 차단을 기다리게 한다
- 왜: 그냥 확인하면 "차단 없음"을 본 직후 상대가 차단했을 때, 차단한 사이인데 친구로 남을 수 있다

### `FriendBlockListener.handle()`

- 하는 일: 차단 이벤트를 받아 친구를 지운다
- 왜: 친구가 차단을 이미 쓰고 있다. 차단이 친구를 직접 부르면 두 도메인이 서로를 부르게 되어 이벤트로 알린다

## 다른 사람이 쓰는 법

- 차단할 때 할 일이 있으면 `MemberBlockedEvent`를 `@EventListener`로 듣는다. 차단과 같은 트랜잭션이라 예외를 던지면 차단도 취소된다
- 차단이 없을 때만 저장해야 하면 `existsBlockBetweenForShare()`를, 보여 주기만 할 때는 `existsBlockBetween()`을 쓴다

## 헷갈리기 쉬운 것

- `PESSIMISTIC_READ`: 읽은 줄을 잠근다(MySQL `for share`). 줄이 없어도 그 자리를 잠가서 새로 저장하지 못하게 한다
- 차단 관계를 "없는 코드"로 답하는 이유: 따로 알려 주면 차단당한 사실이 드러난다
- 탈퇴한 친구는 목록에서만 빠지고 줄은 남는다. 2주 안에 복구하면 다시 나온다

## 한계·다음 이슈

- 친구 요청·수락과 알림은 없다
- 친구 목록은 페이지로 나누지 않고, 친구 수 제한도 없다
