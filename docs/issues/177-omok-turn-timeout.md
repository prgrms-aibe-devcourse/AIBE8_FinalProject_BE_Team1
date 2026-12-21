# #177 오목 대전 한 수 시간 제한

- 이슈: #177 · 담당: 영서 · 작성일: 2026-12-21

## 한 줄 요약

대전에서 한 수에 30초를 주고, 넘기면 돌 없이 차례만 넘긴다. 같은 사람이 3번 연속 넘기면 그 사람이 진다. 판정은 서버가 1초마다 하고, 화면은 판에 담긴 마감 시각으로 스스로 센다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 메시지 | `MATCHED`에 `deadline`(흑의 첫 수 마감) 추가 |
| 메시지 | `BOARD`의 `game`(`OmokGameResponse`)에 `deadline`, `timedOut` 추가. 혼자 두기 API 응답도 같은 모양 (혼자 두기 판은 `deadline: null`) |
| 새 클래스 | `OmokTimeoutScheduler` — 1초마다 마감이 지난 판을 처리하고 두 사람에게 `BOARD`를 보낸다 |
| 새 클래스 | `OmokSocketSender` — 핸들러에 있던 보내기 코드를 옮겼다. 핸들러와 스케줄러가 같이 쓴다 |
| 바뀐 것 | `OmokGame` — 마감(`deadline`), 색별 연속 초과 횟수, `timedOut`. 대전 판 생성자는 만든 시각(`now`)을 받는다 |
| 바뀐 것 | `OmokBattleService` — `timeOutExpiredGames(now)` 추가, 끝난 판 정리를 `endIfOver()` 하나로. `move()`도 판 대신 `OmokBoardResult`를 돌려준다 |
| 새 record | `OmokBoardResult(blackMemberId, whiteMemberId, game)` — 보낼 사람과 잠근 채로 만든 판 스냅숏(그 순간 판을 복사한 것) |
| 바뀐 것 | 혼자 두기 API(돌 두기·무르기·기권)로 대전 판을 바꾸면 403 `OMOK_NOT_PLAYER_EXCEPTION` |

## 흐름

```
매칭: OmokMatchService.match()
     → new OmokGame(id, 흑, 백, now)     deadline = now + 30초 (흑 차례)
     → MATCHED { gameId, stone, deadline } 두 사람에게

돌 두기: MOVE → OmokBattleService.move()
     → synchronized (game) { game.place(stone, row, col, now); 판 스냅숏 만들기 }
          둔 사람의 연속 초과 0으로, 판이 이어지면 deadline = now + 30초, 끝나면 null
     → 스냅숏을 BOARD로 두 사람에게

1초마다: OmokTimeoutScheduler.timeOutExpiredGames()
     → OmokBattleService.timeOutExpiredGames(now)
          판마다 ① isExpired(now)? 아니면 넘어감 (잠그지 않음)
                ② synchronized (game) { timeOutIfExpired(now); 판 스냅숏 만들기 }   잠근 뒤 다시 확인
                     지금 차례 색의 연속 초과 +1
                     3번 미만 → 차례만 넘기고 deadline = now + 30초
                     3번째   → 상대 승리, timedOut = true, deadline = null → 두 사람 대국 중 기록 지움
     → 바뀐 판의 스냅숏마다 OmokSocketSender.sendBoard()
          한 사람·한 판에 못 보내도 나머지는 다 보내고, 실패는 끝에 IllegalStateException으로 던진다

혼자 두기 API로 대전 판 돌 두기·무르기·기권 → 403 OMOK_NOT_PLAYER_EXCEPTION
```

## 핵심 메서드

### `OmokGame.timeOutIfExpired()`

- 하는 일: 마감이 지났으면 지금 차례인 사람의 시간 초과로 처리한다. 바뀌었으면 `true`
- 왜 색별로 세나: "3번 연속"은 같은 사람 기준이다. 흑·백이 번갈아 넘긴 것은 연속이 아니다. 그 색이 한 수라도 두면 0으로 돌아간다
- 왜 다음 마감을 `now`부터 세나: 스케줄러는 최대 1초 늦게 볼 수 있다. 다음 사람은 차례를 받은 때부터 30초를 받는다

```java
int count = timeouts.merge(turn, 1, Integer::sum);
if (count >= MAX_TIMEOUTS) {
    status = GameStatus.winOf(turn.opposite());
    timedOut = true;
    deadline = null;
    return true;
}
turn = turn.opposite();
deadline = now.plus(TURN_TIME);
return true;
```

### `OmokBattleService.timeOutExpiredGames()`

- 하는 일: 메모리의 판을 돌며 마감이 지난 판을 처리하고, 바뀐 판 목록을 돌려준다
- 왜 잠근 뒤 다시 확인하나: ①에서 "마감 지남"을 본 직후, 잠그기 전에 사용자가 돌을 둘 수 있다. 그러면 마감이 늘어나 있다. 다시 보지 않으면 방금 둔 사람의 다음 사람 차례를 뺏는다
- 마감 직후 다음 확인 전(최대 약 1초)에 둔 수는 받아 준다. `move()`에는 마감 검사를 넣지 않았다

```java
if (!game.isExpired(now)) {
    continue;
}
synchronized (game) {
    // 위에서 확인한 뒤 잠그기 전에 돌을 뒀으면 마감이 늘어나 있다. 잠근 채로 다시 확인한다
    if (game.timeOutIfExpired(now)) {
        endIfOver(game);
        changed.add(toResult(game));
    }
}
```

### `OmokGame.requireSolo()`

- 하는 일: 시각 없는 `place(stone, row, col)`·`undo()`·`resign()`은 혼자 두기 판에서만 된다. 대전 판이면 `OMOK_NOT_PLAYER_EXCEPTION`
- 왜: 혼자 두기 API는 로그인 없이 판 번호만으로 부른다. 이 길로 대전 판을 끝내면 `deadline`이 남아 시간 초과가 승패를 뒤집고, 끝난 판을 무르면 `deadline`이 없어 시간 초과가 영영 안 난다. 규칙 객체가 막아서 어느 길로 와도 같다

### `OmokBattleService.toResult()`

- 하는 일: 판을 응답 모양(`OmokGameResponse`)으로 바꿔 보낼 사람과 함께 담는다. 반드시 `synchronized (game)` 안에서 부른다
- 왜: 스케줄러 스레드와 MOVE 스레드가 같은 판을 다룬다. 잠금 밖에서 판을 읽으면 다른 스레드가 바꾸는 중인 판이 섞여 나가거나, 둔 순서 목록을 복사하다 `ConcurrentModificationException`(목록을 읽는 중에 바뀌었다는 예외)이 날 수 있다. 혼자 두기 `OmokService`가 잠금 안에서 응답을 만드는 것과 같은 방식이다

```java
synchronized (game) {
    Stone stone = game.stoneOf(memberId);
    game.place(stone, row, col, Instant.now());
    endIfOver(game);
    return toResult(game);
}
```

### `OmokSocketSender.sendToBoth()`

- 하는 일: 흑에게 보내고, 실패해도 백에게 보낸 뒤 실패를 던진다
- 왜: 예외를 로그만 찍고 삼키지 않는다(CLEAN_CODE 「오류 처리」). 대신 한 사람의 실패가 다른 사람에게 번지지 않게 다 보낸 뒤 던진다. 같은 연결에 두 스레드(메시지 처리, 스케줄러)가 동시에 쓰지 않게 연결마다 `synchronized (session)`으로 보낸다

## 헷갈리기 쉬운 것

- `@Scheduled(fixedRate = 1000)`: 앞 실행이 시작한 때부터 1초마다 돈다. 스프링 스케줄러는 기본 스레드가 1개라 다른 `@Scheduled`와 같은 스레드를 쓴다
- `Instant`: 시간대 없는 한 순간. JSON으로는 `"2026-12-21T01:45:07.115280Z"`(UTC) 글자로 나간다. 화면은 `new Date(deadline)`으로 읽는다
- `Map.merge(key, 1, Integer::sum)`: 값이 없으면 1, 있으면 +1 하고 새 값을 돌려준다
- `addSuppressed()`: 먼저 난 예외에 뒤에 난 예외를 붙여 같이 던진다. 로그에 `Suppressed:`로 함께 찍힌다

## 한계·다음 이슈

- 화면은 자기 시계로 남은 시간을 센다. 서버와 기기 시계가 다르면 그만큼 어긋난다
- 스케줄러 스레드가 1개라, 오래 걸리는 다른 `@Scheduled`(새벽 4시 정리)가 돌면 판정이 늦어질 수 있다. 스레드 수는 팀장 확인 후 정한다
- 끝난 판은 `OmokGameRepository`에 남아 스케줄러가 매초 훑는다 (마감이 없어 바로 넘어간다). 전적 저장 때 같이 정리한다
- 보내는 순서는 막지 못했다. 판은 잠근 채로 만들지만 보내기는 잠금 밖이라, 시간 초과 직후 백이 바로 두면 두 스레드의 편지 순서가 뒤바뀔 수 있다. 그러면 늦게 도착한 옛 판이 새 판을 덮는다. #259에서 판에 버전 번호(`version`)를 붙였다. 화면이 같은 판(id) 안에서 가진 것보다 번호가 작은 판을 버려야 끝난다 (FE 처리). 새 판은 0부터 다시 센다. 잠근 채로 보내지 않은 이유: 느린 연결 하나가 판 전체를 붙잡는다
- 대국 중 연결 끊김(30초 기다리기)은 #178
