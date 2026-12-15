# #155 오목 돌 두기 API

- 이슈: #155 · 담당: 영서 · 작성일: 2026-12-14

## 한 줄 요약

판 번호와 좌표·돌 색을 받아 돌을 두고 판 전체를 돌려주는 API를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/public/omok/games/{gameId}/moves` — 돌을 두고 판 전체를 준다 (200) |
| 새 클래스 | `MoveRequest` — `stone`·`row`·`col` (모두 필수) |
| 바뀐 것 | `OmokService.placeStone()` — 판을 찾아 한 판씩 잠그고 `OmokGame.place()` 호출 |
| 바뀐 것 | `OmokController`, `OmokControllerDocs` — 돌 두기 추가 |

## 흐름

```
POST /api/public/omok/games/{gameId}/moves  {"stone": "BLACK", "row": 7, "col": 7}
     → OmokController.placeStone()
          값이 빠지면 → INVALID_INPUT_EXCEPTION (400), 없는 돌 색 → INVALID_JSON_EXCEPTION (400)
     → OmokService.placeStone()
          ① 판 찾기 → 없으면 OMOK_GAME_NOT_FOUND_EXCEPTION (404)
          ② synchronized (game) 안에서 game.place(stone, row, col)
             끝난 판 → OMOK_GAME_OVER_EXCEPTION (409)
             상대 차례 → OMOK_NOT_YOUR_TURN_EXCEPTION (409)
             판 밖 → OMOK_OUT_OF_BOARD_EXCEPTION (400)
             돌이 있는 자리 → OMOK_ALREADY_PLACED_EXCEPTION (409)
     → 200 판 전체 (5목이면 status BLACK_WIN·WHITE_WIN, winLine 5개)
```

## 핵심 메서드

### `OmokService.placeStone()`

- 하는 일: 판을 찾아 규칙 객체에게 "둬 줘"라고 넘기고, 바뀐 판을 응답으로 바꾼다. 규칙 검사는 `OmokGame`·`OmokBoard`가 한다 (#153)
- 왜: 같은 판에 요청 두 개가 거의 동시에 오면 둘 다 "빈칸이다, 내 차례다"를 통과할 수 있다. 판 객체로 잠가서 하나가 끝날 때까지 다른 하나가 기다리게 했다. 판마다 따로 잠그기 때문에 다른 판끼리는 기다리지 않는다

```java
OmokGame game = findGame(gameId);
synchronized (game) {
    game.place(request.getStone(), request.getRow(), request.getCol());
    return omokMapper.toResponse(game);
}
```

응답을 만드는 것까지 잠금 안에서 한다. 밖에서 만들면 그 사이 다른 요청이 판을 바꿔서 응답이 섞일 수 있다.

## 헷갈리기 쉬운 것

- `synchronized (game)`: 이 판 객체를 잡은 요청 하나만 블록 안으로 들어간다. 서버가 한 대일 때만 통한다 (판이 메모리에 있는 것과 같은 한계)
- 돌 두기 뒤에 판 보기(GET)를 따로 부를 필요가 없다. 응답이 이미 판 전체다

## 한계·다음 이슈

- 돌 색(`stone`)을 화면이 보낸다. 한 화면에서 둘이 번갈아 두기 때문이다. 실시간 대전에서는 접속자에게 서버가 정한 색을 쓰고, 이 판의 참가자인지 확인한다
- 무르기·기권: #156
