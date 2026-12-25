# #361 천년의 대장간 친구 결투

- 이슈: #361 · 담당: Luvys99 · 작성일: 2026-12-24

## 한 줄 요약

친구를 골라 대표 무기끼리 바로 겨루고, 신청한 사람과 방어한 사람이 모두 보상을 받는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/forge/duels/friends/{memberId}` — 친구와 결투한다 |
| 바뀐 API | `GET /api/forge/duels` — 내가 방어한 판도 내 입장으로 나온다. 응답에 `defended` 추가 |
| 바뀐 것 | `ForgeDuelService` — `duelWithFriend()` 추가 |
| 바뀐 것 | `ForgeProfile` — `earnDefenseReward()` 추가 |
| 바뀐 것 | `FriendService` — 다른 도메인이 쓸 `existsFriendBetween()` 추가 |
| 바뀐 것 | `ErrorCode` — `NOT_FRIEND_EXCEPTION`, `FORGE_OPPONENT_NO_WEAPON_EXCEPTION` 추가 |

테이블은 바꾸지 않았다. `forge_duel`과 `forge_profile`에 방어한 쪽 칸이 이미 있었다.

## 흐름

```
POST /api/forge/duels/friends/{memberId} → ForgeDuelService.duelWithFriend()
          ① 친구인지 확인 (아니면 403 NOT_FRIEND_EXCEPTION)
          ② 상대가 탈퇴했는지 확인 (했으면 404 MEMBER_NOT_FOUND_EXCEPTION)
          ③ 상대가 대장간에 온 적 있는지 확인 (없으면 409 FORGE_OPPONENT_NO_WEAPON_EXCEPTION)
          ④ 두 프로필을 id가 작은 쪽부터 잠근다
          ⑤ 두 대표 무기 조회 (내 것이 없으면 409 FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION, 상대 것이 없으면 ③과 같은 409)
          ⑥ 오늘 횟수 사용 (더미와 합쳐 10번, 넘으면 409 FORGE_DUEL_LIMIT_EXCEPTION)
          ⑦ 전투력 × 운으로 점수를 내고 승패를 정한다
          ⑧ 두 사람의 골드·전적을 올리고 기록을 한 줄 남긴다
     → 200 결과, 내 골드, 남은 횟수
```

## 핵심 메서드

### `ForgeDuelService.duelWithFriend()`

- 하는 일: 두 사람의 프로필을 잠그고 결투 한 판을 처리한다
- 왜: 신청한 사람부터 잠그면, 둘이 동시에 서로 신청했을 때 각자 자기 것을 잠근 채 상대 것을 기다려 멈춘다(교착). 누가 신청하든 id가 작은 쪽부터 잠그면 한쪽이 기다렸다가 차례로 처리된다

```java
ForgeProfile lowProfile = forgeProfileService.lockProfile(Math.min(memberId, friendId));
ForgeProfile highProfile = forgeProfileService.lockProfile(Math.max(memberId, friendId));
```

### `ForgeProfile.earnDefenseReward()`

- 하는 일: 방어 보상을 받고 실제로 받은 골드를 돌려준다. 오늘 10번을 다 받았으면 0
- 왜: 신청 10판과 방어 10판을 합쳐 하루 최대 20판치를 받는다. 강화 확률이 낮아 골드를 넉넉히 벌어야 계속 강화한다

### `ForgeDuelMapper.toResponse()`

- 하는 일: 결투 한 줄을 보는 사람 입장으로 바꾼다
- 왜: 기록은 신청한 사람 기준으로 한 줄만 남긴다. 방어한 사람이 볼 때는 양쪽을 바꾸고 결과를 뒤집는다

## 다른 사람이 쓰는 법

- 친구인지는 `FriendService.existsFriendBetween(memberId, otherMemberId)`로 확인한다. 순서는 상관없다
- 탈퇴한 회원도 친구 줄은 남아 있다. `MemberService.getMember()`로 탈퇴했는지 함께 확인한다

## 헷갈리기 쉬운 것

- 방어 보상을 다 받은 뒤에도 결투는 되고 전적도 쌓인다. 골드만 0이다
- 대장간에 온 적 없는 친구를 `lockProfile()`로 잠그면 프로필과 첫 무기가 생긴다. 그래서 먼저 `hasProfile()`로 확인한다

## 한계·다음 이슈

- 프론트 화면은 다음 이슈에서 만든다
- 결투를 당해도 알림은 없다. 결투 기록에서 본다
- 같은 친구에게 거는 횟수는 제한하지 않는다
- 골드가 쌓이는 속도는 다시 모의 실험하지 않았다. `docs/forge/README.md`의 "첫 +20까지 약 13일"은 하루 10판 기준이라 방어 보상까지 받으면 더 빠르다
