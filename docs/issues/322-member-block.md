# #322 회원 차단

- 이슈: #322 · 담당: Luvys99 · 작성일: 2026-12-24

## 한 줄 요약

회원이 다른 회원을 차단하고, 내 차단 목록을 보고, 차단을 풀 수 있다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/blocks` — 회원을 차단한다 |
| API | `GET /api/blocks` — 내가 차단한 회원을 최근 순서로 본다 |
| API | `DELETE /api/blocks/{memberId}` — 내가 한 차단을 푼다 |
| 새 테이블 | `member_block` — 막은 회원(`blocker_id`)과 막힌 회원(`blocked_id`)을 한 줄로 저장한다 |
| 새 클래스 | `MemberBlockService` — 차단·해제·목록, 다른 도메인이 쓸 차단 여부 확인 |
| 바뀐 것 | `ErrorCode` — `SELF_BLOCK_EXCEPTION` 추가 |

## 흐름

```
POST /api/blocks → MemberBlockController.createBlock()
     → MemberBlockService.createBlock()
          ① 나 자신인지 확인 (맞으면 400 SELF_BLOCK_EXCEPTION)
          ② 상대 회원 조회 (없거나 탈퇴했으면 404 MEMBER_NOT_FOUND_EXCEPTION)
          ③ 없을 때만 저장
     → 새로 저장했으면 201, 이미 차단했으면 200

GET /api/blocks → MemberBlockService.getBlockedMembers()
          ① 내가 막은 회원 id를 최근 순서로 조회
          ② 닉네임을 한 번에 조회 (탈퇴한 회원은 빠진다)
     → 200

DELETE /api/blocks/{memberId} → MemberBlockService.deleteBlock()
          ① 내가 막은 줄만 삭제 (없어도 그대로 끝난다)
     → 204
```

## 핵심 메서드

### `MemberBlockRepository.createIfAbsent()`

- 하는 일: 차단이 없으면 저장하고 1, 이미 있으면 그대로 두고 0을 돌려준다
- 왜: 조회한 뒤 저장하면 동시에 온 두 요청이 모두 "없음"을 보고 저장해 하나가 unique 에러로 실패한다. 저장과 중복 확인을 DB가 한 번에 한다

```sql
insert ignore into member_block (blocker_id, blocked_id, created_at, updated_at)
values (:blockerId, :blockedId, :now, :now)
```

### `MemberBlockService.existsBlockBetween()`

- 하는 일: 둘 중 한쪽이라도 차단했으면 true
- 왜: 한쪽만 막아도 서로 안 보여야 한다. 차단은 방향마다 한 줄이라 두 방향을 모두 확인한다. 서로 막았을 때 한 명이 풀어도 다른 줄이 남아 계속 true다

```java
return memberBlockRepository.existsByBlockerIdAndBlockedId(memberId, otherMemberId)
        || memberBlockRepository.existsByBlockerIdAndBlockedId(otherMemberId, memberId);
```

## 다른 사람이 쓰는 법

- 두 회원이 차단 관계인지는 `MemberBlockService.existsBlockBetween(memberId, otherMemberId)`로 확인한다. 순서는 상관없다
- 두 사람을 확인하는 메서드다. 글 목록처럼 여러 명을 거를 때 반복해서 부르면 쿼리가 많이 나간다. 그때는 id 목록을 받는 메서드를 추가한다

## 헷갈리기 쉬운 것

- `insert ignore`: MySQL 문법. unique 키가 겹치면 에러 대신 저장을 건너뛴다. 중복 말고 다른 저장 에러도 경고로 넘길 수 있어서, 값은 저장하기 전에 확인한다
- 탈퇴한 회원은 목록에서만 빠지고 차단 줄은 남는다. 2주 안에 복구하면 다시 목록에 나온다

## 한계·다음 이슈

- 차단 목록은 페이지로 나누지 않는다
- #323 친구: 추가할 때 차단 관계를 확인하고, 차단하면 친구를 끊는다
- 커뮤니티 글 숨기기, 익명 채팅에서 차단은 각 기능을 만들 때 한다
