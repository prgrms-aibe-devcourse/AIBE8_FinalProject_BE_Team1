# #176 오목 대전 돌 두기

- 이슈: #176 · 담당: 영서 · 작성일: 2026-12-18

## 한 줄 요약

WebSocket으로 `{"type":"MOVE","row":7,"col":7}`을 받으면 보낸 사람의 색으로 돌을 두고, 두 사람에게 판 전체를 보낸다. 판이 끝나면 두 사람의 "대국 중" 기록을 지운다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 메시지 | 화면 → 서버 `{"type":"MOVE","row":7,"col":7}` (판 번호·색은 보내지 않는다) |
| 메시지 | 서버 → 흑·백 둘 다 `{"type":"BOARD","game":{판 전체}}` (`OmokGameResponse`, 혼자 두기 응답과 같은 모양) |
| 새 클래스 | `OmokBattleService.move(memberId, row, col)` — 판 찾기 → 색 알기 → 두기 → 끝나면 기록 지우기 |
| 새 record | `OmokSocketBoardResponse(type, game)` |
| 바뀐 것 | `OmokGame.stoneOf(memberId)` — 회원 번호로 돌 색. 참가자가 아니면 예외 |
| 바뀐 것 | `OmokSocketRequest` — `row`, `col` 추가 (`Integer`, MATCH 때는 `null`) |
| 바뀐 것 | `OmokWebSocketHandler` — `MOVE` 분기, `sendBoard()` |
| 에러 | `OMOK_NOT_PLAYING_EXCEPTION`(409, 대국 중 아님), `OMOK_NOT_PLAYER_EXCEPTION`(403, 판의 참가자 아님) |

## 흐름

```
socket.send('{"type":"MOVE","row":7,"col":7}')
     → OmokWebSocketHandler.handleTextMessage()   type이 MOVE
     → OmokBattleService.move(memberId, 7, 7)
          ① 회원 번호 → 판 번호   없으면 OMOK_NOT_PLAYING_EXCEPTION
          ② 판 번호 → 판          없으면 OMOK_GAME_NOT_FOUND_EXCEPTION
          ③ row·col이 null이면    OMOK_OUT_OF_BOARD_EXCEPTION
          ④ synchronized (game) {
               stone = game.stoneOf(memberId)
               game.place(stone, 7, 7)   상대 차례·이미 돌·판 밖·끝난 판은 place가 막는다
               끝났으면(승리·무승부) 흑·백 deleteMember → 둘 다 다시 MATCH 가능
             }
     → sendBoard(game): 흑·백에게 같은 BOARD

예외(BusinessException) → 보낸 사람에게만 ERROR (#175에서 만든 catch)
```

## 핵심 메서드

### `OmokBattleService.move()`

- 하는 일: 보낸 사람의 판을 찾아 그 사람의 색으로 둔다
- 왜 판 번호를 받지 않나: 화면에 판이 하나뿐이고, 서버가 회원 번호 → 판 번호 Map(#175)으로 찾을 수 있다. 판 번호를 받으면 "이 판의 참가자인가?"를 따로 검사해야 하지만, 받지 않으면 **남의 판에 둘 방법 자체가 없다**
- 왜 색을 받지 않나: 화면이 색을 보내면 콘솔에서 상대 색으로 바꿔 보낼 수 있다. 색은 판이 알고 있는 흑·백 회원 번호로 서버가 정한다
- 왜 판마다 잠그나: 흑이 빠르게 두 번 누르면 두 요청이 둘 다 "흑 차례"를 통과해 두 수를 둘 수 있다. "색 알기 → 두기 → 끝났으면 지우기"를 판 단위로 잠근다. 다른 판끼리는 기다리지 않는다

```java
synchronized (game) {
    Stone stone = game.stoneOf(memberId);
    game.place(stone, row, col);
    if (game.getStatus() != GameStatus.PLAYING) { ... deleteMember(흑·백) }
}
```

### `OmokGame.stoneOf()`

- 하는 일: 흑 번호와 같으면 BLACK, 백 번호와 같으면 WHITE, 아니면 예외
- 왜: 판이 흑·백을 알고 있으니 판에게 묻는다 ("규칙은 객체가 갖는다", #153)

```java
if (memberId.equals(blackMemberId)) return Stone.BLACK;
```

## 헷갈리기 쉬운 것

- `Long`은 `==`가 아니라 `equals`로 비교한다. `Long`은 객체라서 `==`는 "같은 객체인가"를 본다. -128~127만 같은 객체를 재사용해서, 작은 번호로 테스트하면 `==`도 통과하고 실제 회원 번호(128 이상)에서 틀린다
- `memberId.equals(blackMemberId)` 순서: 혼자 두기 판은 `blackMemberId`가 `null`이라, 앞에 두면 `NullPointerException`
- `Integer` `null`을 `int` 인자에 넘기면 `NullPointerException`이다. `BusinessException`이 아니라 `catch`가 못 잡고 연결이 끊긴다(1011) → 서비스 맨 위에서 막는다
- `OmokGame`은 빈이 아니다. 판마다 `new`로 만들고 저장소에서 꺼내 쓴다. 핸들러 필드로 주입받을 수 없다
- `orElseThrow(() -> new ...)`: `Optional`이 비었으면 예외, 있으면 꺼낸다

## 한계·다음 이슈

- 무르기·기권은 아직 대전에 없다 (무르기는 상대 허락 필요)
- 한 수 30초 제한은 #177, 대국 중 연결 끊김(30초 기다리기)은 #178
- 끝난 판은 판 보관함(`games`)에 남는다. 전적 저장을 만들 때 같이 정리한다
