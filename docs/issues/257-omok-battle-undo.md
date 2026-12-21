# #257 오목 대전 무르기 (상대 허락)

- 이슈: #257 · 담당: 영서 · 작성일: 2026-12-21

## 한 줄 요약

마지막 수를 둔 사람이 무르기를 요청하고, 상대가 수락하면 그 수를 뺀다. 요청·수락·거절 모두 판(`BOARD`)으로 두 사람에게 간다. 요청 중에도 시간은 흐른다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 메시지 | 화면 → 서버 `{"type":"UNDO_REQUEST"}` · `{"type":"UNDO_ACCEPT"}` · `{"type":"UNDO_REJECT"}` |
| 메시지 | 서버 → 흑·백 둘 다 `BOARD`. 요청 중이면 `game.undoRequestedBy`에 요청한 색, 아니면 `null` |
| 메시지 | `game.undoRejected` — 마지막 수에 대한 무르기가 이미 거절됐는지. `true`면 화면은 [무르기]를 끈다 (새 수가 놓이면 `false`) |
| 새 메서드 | `OmokGame.requestUndo()` · `acceptUndo()` · `rejectUndo()` |
| 새 메서드 | `OmokBoard.stoneAt(row, col)` — 그 칸의 돌 색 |
| 바뀐 것 | `OmokBattleService` — 무르기 3개 추가. 돌 두기·기권·무르기가 `changeGame()` 하나로 "판 찾기 → 잠금 → 바꾸기 → 끝났으면 기록 삭제 → 스냅숏"을 같이 쓴다 |
| 에러 | `OMOK_UNDO_ALREADY_REQUESTED_EXCEPTION`(409, 답 받기 전 또 요청), `OMOK_UNDO_NOT_REQUESTED_EXCEPTION`(409, 받은 요청 없이 수락·거절) |

## 흐름

```
흑이 둔 뒤 (지금 백 차례, 백의 30초가 흐르는 중)
흑 UNDO_REQUEST → OmokBattleService.requestUndo(흑)
     → changeGame: 판 찾기(없으면 OMOK_NOT_PLAYING_EXCEPTION) → synchronized (game)
          game.requestUndo(흑)
            끝난 판                              → OMOK_GAME_OVER_EXCEPTION
            둔 수 없음 / 지금 내 차례 / 마지막 돌이 내 것이 아님 → OMOK_NOTHING_TO_UNDO_EXCEPTION
            이미 요청함 / 이 수로 요청했다가 거절됨 → OMOK_UNDO_ALREADY_REQUESTED_EXCEPTION
            undoRequestedBy = BLACK, version +1 (차례·마감 그대로)
     → BOARD 두 사람에게 → 백 화면에 수락·거절

백 UNDO_ACCEPT → acceptUndo(백): 흑의 마지막 수 빼기, 흑 차례, 마감 = 지금 + 30초, 요청 없앰
백 UNDO_REJECT → rejectUndo(백): 판 그대로, 요청만 없앰. 흑은 이 수로 다시 요청할 수 없다 (새 수를 두면 다시 가능)
   받은 요청 없음 / 내가 보낸 요청 → OMOK_UNDO_NOT_REQUESTED_EXCEPTION

답 대신 백이 두거나, 백이 시간을 넘기면 → 요청은 없어진다 (무르지 않음)
```

## 핵심 메서드

### `OmokGame.requestUndo()`

- 하는 일: 마지막 수를 둔 사람만, 상대가 답하기 전까지 한 번 요청한다
- 왜 마지막 돌의 주인까지 보나: "지금 상대 차례"만 보면 틀린다. 백이 둔 뒤 흑이 시간을 넘기면 지금은 백 차례인데 마지막 돌은 백의 것이다. 그때 흑이 요청하면 백의 수를 무르게 된다
- 왜 시간을 멈추지 않나: 요청하는 사람은 방금 둔 사람이라 지금은 상대 차례다. 흐르는 건 상대(답할 사람)의 시간이라, 답을 미루는 쪽이 손해를 본다. 멈추면 "답을 기다리는 상태"와 답이 없을 때 처리가 더 필요하다

```java
if (moves.isEmpty()
        || turn == stone
        || board.stoneAt(moves.getLast().row(), moves.getLast().col()) != stone) {
    throw new BusinessException(ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
}
```

### `OmokGame.acceptUndo()`

- 하는 일: 요청한 사람의 마지막 수를 빼고 그 사람 차례로 되돌린다. 다시 두라고 마감을 지금부터 30초로 정한다
- 왜 판으로 보내나: 요청도 판의 상태(`undoRequestedBy`)로 둔다. 새로고침하거나 메시지를 놓쳐도 다음 판에서 요청이 보이고, `version`이 올라 늦게 온 옛 판도 걸러진다 (#259)

```java
requireUndoRequestTo(stoneOf(memberId));
version++;
takeBackLastMove();
turn = undoRequestedBy;
undoRequestedBy = null;
deadline = now.plus(TURN_TIME);
```

### `OmokBattleService.changeGame()`

- 하는 일: 회원의 진행 중 판을 잠그고 바꾼 뒤, 끝났으면 기록을 지우고 보낼 판을 잠근 채로 만든다
- 왜: 돌 두기·기권·무르기 3개가 같은 5줄을 되풀이했다. 바꾸는 부분만 넘긴다

## 정한 규칙

- **요청 중에도 시간은 흐른다.** 흐르는 건 답할 사람(상대)의 시간이다. 답을 미루면 그 사람의 시간이 줄고, 넘기면 그 사람의 연속 시간 초과가 1 오른다
- **답 대신 돌을 두거나 시간을 넘기면 요청은 없어지고 무르지 않는다.** 그 뒤에는 마지막 돌이 상대 것이 되거나(상대가 둠) 내 차례가 되어(상대가 시간을 넘김) 같은 수로 다시 요청할 수 없다
- **한 수에 한 번.** 거절된 수로는 다시 요청할 수 없다. 거절 → 즉시 재요청으로 상대 시간을 줄이지 못하게 한다 (`undoRejected`, 돌이 놓이면 지운다)
- 수락 뒤 요청한 사람의 연속 시간 초과 횟수는 되돌리지 않는다 (그 수를 둘 때 0이 된 채로 둔다)

## 헷갈리기 쉬운 것

- `Consumer<OmokGame>`: "판을 받아 무언가 하는" 함수를 값처럼 넘기는 자바 타입. `game -> game.resignBy(memberId)`처럼 쓴다

## 한계·다음 이슈

- 요청은 한 판에 동시에 하나, 한 수에 한 번. 한 판 전체의 무르기 횟수 제한은 없다
- 화면(수락·거절 창)은 FE #172
