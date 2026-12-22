# #297 천년의 대장간 더미 결투

- 이슈: #297 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

`POST /api/forge/duels`로 내 대표 무기와 같은 전투력의 더미와 겨뤄 골드를 받고(하루 10번), `GET /api/forge/duels`로 최근 20판 기록을 본다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/forge/duels` — `{ duel: { id, result, myScore, opponentScore, myWeapon, dummy, opponentNickname, opponentWeapon, opponentPower, rewardGold, duelAt }, gold, remainingDuels }` |
| API | `GET /api/forge/duels` — 내가 신청한 결투, 최근 것부터 20판 (`duel`과 같은 모양) |
| 새 클래스 | `ForgeDuelService`, `ForgeDuelMapper`, `ForgeDuelResponse`, `ForgeDuelResultResponse` |
| 바뀐 것 | `ForgeRule.duelReward(level, result, myPower, opponentPower)` — 이기면 단계 차이 배수. `ForgeProfile.countDuel`·`recordDuel`. `Duel.againstDummy`. ErrorCode `FORGE_DUEL_LIMIT_EXCEPTION`·`FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION` (409) |

## 흐름

```
POST /api/forge/duels → ForgeController.duel (로그인 안 하면 401)
     → ForgeDuelService.duelWithDummy
          ① ForgeProfileService.lockProfile — 프로필 행을 잠근다
          ② 대표 무기 (없거나 부서졌으면 409 FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION, 횟수를 쓰지 않는다)
          ③ ForgeProfile.countDuel(오늘) — 하루 10번 넘으면 409 FORGE_DUEL_LIMIT_EXCEPTION
          ④ 내 점수 = 전투력 × 운, 더미 점수 = 같은 전투력 × 운 (운 0.95~1.05, 소수점 둘째 자리까지)
          ⑤ 남긴 점수끼리 비교 → WIN · DRAW · LOSE
          ⑥ 보상 = ForgeRule.duelReward(대표 무기 단계, 결과, 내 전투력, 상대 전투력) → 골드·전적에 더함
          ⑦ 결투 기록 저장 (더미라 상대 회원·무기 칸은 비움)
     → 200 { duel, gold, remainingDuels }
```

## 핵심 메서드

### `ForgeDuelService.duelWithDummy()`

- 하는 일: 위 흐름
- 왜 점수를 소수점 둘째 자리로 반올림한 뒤 비교하나: 반올림 전 값으로 비교하면 화면에는 "100.00 : 100.00"인데 승패가 갈리는 경우가 생긴다. 남긴 값끼리 비교하면 화면과 결과가 늘 같다
- 왜 대표 무기를 확인한 뒤에 횟수를 쓰나: 대표 무기가 없어 거절된 신청이 하루 횟수를 깎지 않게
- 더미는 내 전투력과 같아서 운만으로 갈린다 (승률 약 50%, 보상 배수 늘 100%)

```java
profile.countDuel(today);
BigDecimal myScore = rollScore(power);
BigDecimal dummyScore = rollScore(power);
DuelResult result = judge(myScore, dummyScore);
```

### `ForgeRule.duelReward(level, result, myPower, opponentPower)`

- 기본 보상(단계별 승·무·패)에, 이겼을 때만 상대와의 단계 차이 배수(30% ~ 200%)를 곱한다. 친구 결투가 생기면 상대 전투력만 바꿔 넣으면 된다

## 헷갈리기 쉬운 것

- `BigDecimal.compareTo`: 100.0과 100.00을 같다고 본다 (`equals`는 자리수까지 비교해서 다르다고 본다). 점수 비교는 `compareTo`로 한다

## 한계·다음 이슈

- 친구 결투(상대의 대표 무기로 겨루기, 방어 보상 하루 10번)는 친구 도메인이 생긴 뒤. `forge_duel`의 상대 칸·`defender_reward_gold`, 프로필의 방어 보상 횟수 칸은 그때 쓴다
- 결투 기록은 내가 신청한 것만 보여 준다. 친구 결투가 생기면 방어한 것도 함께 보여 준다
- 무기 구성 v2(61종, docs/forge/weapons.md)로 서버를 맞추는 일은 따로 (docs/forge/README.md 3장)

## 확인

- 별도 DB(`teum_297`)에서 `./gradlew build` 통과 (테스트 935개)
- `ForgeDuelServiceTest` 7개(운을 정해 승·패·무, 단계별 보상, 하루 10번, 대표 무기 없음, 기록 순서), `ForgeDuelConcurrencyTest`: 12번 동시 신청 → 10번만 결투. 프로필 잠금(`@Lock`)을 빼면 실패함을 확인
- 앱을 띄워 요청: 로그인 없이 401 → 결투 10번(승 6 · 패 4, 승 5,000 · 패 1,000, 골드 34,000, 남은 횟수 9 → 0) → 11번째 409 → `/me` 전적 6승 4패 → 기록 10판, 최근 것부터
