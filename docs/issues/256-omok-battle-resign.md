# #256 오목 대전 기권

- 이슈: #256 · 담당: 영서 · 작성일: 2026-12-21

## 한 줄 요약

대국 중 `{"type":"RESIGN"}`을 보내면 보낸 사람이 지고, 두 사람에게 끝난 판 전체(`BOARD`)를 보낸다. 혼자 두기에만 있던 기권을 대전으로 옮겼다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 메시지 | 화면 → 서버 `{"type":"RESIGN"}` (판 번호·색은 보내지 않는다) |
| 메시지 | 서버 → 흑·백 둘 다 `BOARD` (`status` 상대 승리, `resigned: true`, `deadline: null`) |
| 새 메서드 | `OmokGame.resignBy(memberId)` — 회원 번호로 색을 찾아 기권. 마감을 없앤다 |
| 새 메서드 | `OmokBattleService.resign(memberId)` — 판 찾기 → 잠그고 기권 → 대국 중 기록 지우기 → 스냅숏 |
| 바뀐 것 | `OmokBattleService.findPlayingGame()` — `move`·`resign`이 같이 쓰는 "회원의 진행 중 판 찾기" |
| 바뀐 것 | `OmokWebSocketHandler` — `RESIGN` 분기 |

## 흐름

```
socket.send('{"type":"RESIGN"}')
     → OmokWebSocketHandler.handleTextMessage()   type이 RESIGN
     → OmokBattleService.resign(memberId)
          ① findPlayingGame: 회원 번호 → 판 번호 → 판   없으면 OMOK_NOT_PLAYING_EXCEPTION
          ② synchronized (game) {
               game.resignBy(memberId)      참가자 아님 → OMOK_NOT_PLAYER_EXCEPTION
                                             이미 끝난 판 → OMOK_GAME_OVER_EXCEPTION
                  상대 승리, resigned = true, version +1, deadline = null
               endIfOver(game)              흑·백 대국 중 기록 삭제 → 둘 다 다시 MATCH 가능
               스냅숏(toResult)
             }
     → sendBoard: 흑·백에게 같은 BOARD

예외(BusinessException) → 보낸 사람에게만 ERROR
```

## 핵심 메서드

### `OmokGame.resignBy()`

- 하는 일: 회원 번호로 색을 찾아 그 색의 상대를 이기게 하고, 마감을 없앤다
- 왜 색이 아니라 회원 번호를 받나: 돌 두기(#176)와 같다. 색을 화면에서 받으면 상대 색으로 바꿔 보내 상대를 기권시킬 수 있다. 판이 아는 흑·백 번호로 서버가 정한다
- 왜 혼자 두기 `resign(Stone)`과 따로 두나: 혼자 두기 메서드는 대전 판을 거절한다(#177 `requireSolo`). 혼자 두기를 지울 때(#258) 그 메서드만 지우면 된다. 끝내는 규칙은 `endByResign()` 하나를 같이 쓴다
- 상대 차례에도 기권할 수 있다

```java
public void resignBy(Long memberId) {
    endByResign(stoneOf(memberId));
    deadline = null;
}
```

### `OmokBattleService.resign()`

- 하는 일: 판을 잠그고 기권시킨 뒤, 끝난 판이니 두 사람의 대국 중 기록을 지운다
- 왜 잠그나: 같은 순간 상대가 돌을 두거나 스케줄러가 시간 초과로 처리할 수 있다. 셋 다 같은 판 잠금을 쓴다. 기권이 먼저면 마감이 없어져 시간 초과가 결과를 바꾸지 않는다

```java
synchronized (game) {
    game.resignBy(memberId);
    endIfOver(game);
    return toResult(game);
}
```

## 한계·다음 이슈

- 기권을 실수로 누르는 것을 막는 확인은 화면이 한다 (혼자 두기 화면은 두 번 눌러야 기권)
- 대전 무르기는 #257, 혼자 두기 제거는 #258
