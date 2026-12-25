# #371 천년의 대장간 5합 전투와 결투 보상 조정

- 이슈: #371 · 담당: Luvys99 · 작성일: 2026-12-24

## 한 줄 요약

결투 한 판을 5번 치고받게 바꿔 운의 쏠림을 줄이고, AI(더미)를 조금 약하게, 보상을 2배로 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 API | `POST /api/forge/duels`, `POST /api/forge/duels/friends/{memberId}` — 응답에 타격 5번 `rounds` 추가 |
| 바뀐 값 | `GET /api/forge/catalog` — `duel.luckPercent` 5 → 10 (이제 타격 한 번의 운), `duel.rewards` 2배 |
| 바뀐 것 | `ForgeRule` — `DUEL_ROUNDS`, `DUEL_LUCK`, `dummyPower()`, 결투 보상표 |
| 바뀐 것 | `ForgeDuelService` — `fight()`로 5합을 만들고 `averageOf()`로 점수를 낸다 |

테이블은 바꾸지 않았다. 타격값은 저장하지 않는다.

## 흐름

```
POST /api/forge/duels → ForgeDuelService.duelWithDummy()
          ① 내 전투력(계정 보너스 포함)과 더미 전투력(무기 전투력의 94%)을 구한다
          ② fight(): 5번 치고받는다. 타격 = 전투력 × 운(0.9 ~ 1.1)
          ③ averageOf(): 5번의 평균이 점수. 점수끼리 비교해 승패를 정한다
          ④ 골드·전적을 올리고 점수와 결과만 저장한다
     → 200 결과, rounds, 내 골드, 남은 횟수
```

친구 결투도 ②③이 같다. 더미의 94%는 친구에게 적용하지 않는다.

## 핵심 메서드

### `ForgeDuelService.fight()`

- 하는 일: 내 타격과 상대 타격을 5번 만든다
- 왜: 운을 한 번만 굴리면 그 한 번이 판을 정한다. 5번을 평균 내면 한 방은 크게 출렁여도 점수는 안정된다

```java
return IntStream.range(0, ForgeRule.DUEL_ROUNDS)
        .mapToObj(round -> new DuelRound(rollHit(myPower), rollHit(opponentPower)))
        .toList();
```

### `ForgeRule.dummyPower()`

- 하는 일: 더미의 전투력을 내 무기 전투력의 94%로 정한다
- 왜: 전투력이 같으면 운의 폭을 아무리 줄여도 승률은 50%다. 같은 무기의 AI를 약 95% 이기게 하려면 전투력에 차이가 있어야 한다

## 헷갈리기 쉬운 것

- 친구와는 전투력이 같으면 50%다. 한쪽의 승리가 다른 쪽의 패배라서 둘 다 자주 이길 수는 없다
- 더미가 약해도 보상 배수는 100%다. 배수는 무기끼리의 단계 차이로 정한다
- 결투 기록(`GET /api/forge/duels`)에는 `rounds`가 없다. 결투 직후 응답에만 있다
- 강화 비용만 줄이면 안 된다. 판매가가 그대로면 강화해서 되파는 것으로 골드가 불어날 수 있다

## 한계·다음 이슈

- 전투 연출, 배틀 로그, 친구 고르기 화면은 프론트 이슈에서 만든다
- 첫 +20까지 걸리는 기간은 모의 실험 값이다. 각성으로 레전더리를 얻는 길은 넣지 않았다
