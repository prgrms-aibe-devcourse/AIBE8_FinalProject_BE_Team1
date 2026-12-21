# #259 오목 대전 판 버전 번호

- 이슈: #259 · 담당: 영서 · 작성일: 2026-12-21

## 한 줄 요약

판이 바뀔 때마다 1씩 오르는 버전 번호(`version`)를 판 응답에 담았다. 화면은 같은 판에서 가진 것보다 작은 번호의 판을 버려, 늦게 도착한 옛 판이 새 판을 덮지 않게 한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `OmokGame` — `version` 필드. 돌 두기·시간 초과·무르기·기권으로 판이 바뀔 때마다 1 증가 |
| 응답 | `OmokGameResponse`에 `version` (BOARD의 `game`, 혼자 두기 API 응답 모두) |
| 문서 | `docs/issues/177-omok-turn-timeout.md` 「한계」의 "별도 이슈" 문장을 #259로 고침 |

## 흐름

```
판이 두 길로 바뀐다 (둘 다 synchronized (game) 안)
  MOVE        → OmokBattleService.move()               → game.place()           version +1 → 스냅숏
  1초마다     → OmokBattleService.timeOutExpiredGames() → game.timeOutIfExpired() version +1 → 스냅숏
     → 보내기는 잠금 밖이라 두 편지의 도착 순서는 바뀔 수 있다

화면 (FE)
  MATCHED 받음              → 그 판을 version 0으로 본다
  BOARD 받음, 같은 gameId에서
     받은 version > 가진 version → 판을 바꾼다
     받은 version ≤ 가진 version → 버린다 (늦게 온 옛 판)
```

예: 흑 마감이 지나 스케줄러가 판 A(version 5)를 만든 직후 백이 둬서 판 B(version 6)가 생긴다. B가 먼저 도착하면, 늦게 온 A는 5 < 6이라 버린다.

## 핵심 메서드

### `OmokGame.placeStone()` · `timeOutIfExpired()`

- 하는 일: 판이 실제로 바뀌는 순간에만 `version++`
- 왜 검사 뒤에 올리나: 상대 차례·돌 있는 자리처럼 거절된 돌 두기, 마감 전이라 아무 일도 없던 확인은 판이 그대로라 번호도 그대로여야 한다
- 왜 따로 잠그지 않나: 판을 바꾸는 곳과 보낼 스냅숏을 만드는 곳이 이미 같은 `synchronized (game)` 안이다 (#177). 번호와 판 모양이 항상 같이 정해진다

```java
// 2) 돌 놓기
version++;
board.put(stone, row, col);
moves.add(new Position(row, col));
```

## 다른 사람이 쓰는 법

- `version`은 `long`, 판(`gameId`)마다 0부터 센다. **다른 판끼리는 비교하지 않는다.** 앞 판이 40으로 끝나도 새 판의 첫 BOARD는 1이다
- MATCHED에는 `version`이 없다. 판 모양을 싣지 않고, 판은 0에서 시작하기 때문이다. 화면은 MATCHED를 받으면 그 판을 0으로 본다
- 백 연결이 느리면 흑의 첫 BOARD(1)가 백의 MATCHED보다 먼저 닿을 수 있다. 같은 `gameId`에서 이미 더 큰 번호를 가졌으면 판은 두고 `stone`·`gameId`만 받는다

## 한계·다음 이슈

- 버리는 처리는 화면이 해야 끝난다. FE 오목 화면을 매칭 대전으로 바꿀 때(FE #172) 같이 넣는다
- 잠근 채로 보내는 방법은 쓰지 않았다. 서비스가 소켓 전송을 알게 되고, 느린 연결 하나가 판의 잠금을 붙잡는다
