# #156 오목 무르기·기권 API

- 이슈: #156 · 담당: 영서 · 작성일: 2026-12-14

## 한 줄 요약

마지막 한 수를 무르는 API와 기권 API를 만들었다. 이것으로 오목 한 판(새 판 → 두기 → 무르기·기권)을 API로 끝까지 둘 수 있다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/public/omok/games/{gameId}/undo` — 마지막 한 수 무르기 (200) |
| API | `POST /api/public/omok/games/{gameId}/resign` — 기권, 상대 승리 (200) |
| 새 클래스 | `ResignRequest` — 기권하는 쪽 `stone` (필수) |
| 바뀐 것 | `OmokService.undo()`·`resign()`, `OmokController`, `OmokControllerDocs` |

## 흐름

```
POST /api/public/omok/games/{gameId}/undo
     → OmokService.undo()
          ① 판 찾기 → 없으면 OMOK_GAME_NOT_FOUND_EXCEPTION (404)
          ② synchronized (game) 안에서 game.undo()
             둔 수가 없거나 기권한 판 → OMOK_NOTHING_TO_UNDO_EXCEPTION (409)
     → 200 판 전체 (이긴 수를 물렀으면 status PLAYING, 같은 사람 차례)

POST /api/public/omok/games/{gameId}/resign  {"stone": "BLACK"}
     → OmokService.resign()
          ① 판 찾기
          ② synchronized (game) 안에서 game.resign(stone)
             끝난 판 → OMOK_GAME_OVER_EXCEPTION (409)
     → 200 판 전체 (상대 승리, resigned true)
```

## 핵심 메서드

### `OmokService.undo()`·`resign()`

- 하는 일: 돌 두기(#155)와 같다. 판을 찾아 잠그고 규칙 객체에게 넘긴다. "이긴 수를 물리면 차례를 그대로 둔다", "기권한 판은 무를 수 없다" 같은 규칙은 `OmokGame`이 안다 (#153)
- 왜: 무르기·기권도 판을 바꾸므로 돌 두기와 동시에 들어오면 섞일 수 있다. 같은 판 객체로 잠근다

```java
synchronized (game) {
    game.undo();
    return omokMapper.toResponse(game);
}
```

## 헷갈리기 쉬운 것

- 기권은 예외가 아니라 정상 요청이다. 판을 끝내고 200으로 판 전체를 준다. `status`만으로는 "승리"와 "기권승"을 구분할 수 없어서 `resigned`를 본다

## 한계·다음 이슈

- 지금은 한 화면이라 바로 무른다. 실시간 대전에서는 상대에게 무르기를 요청하고 허락했을 때만 `undo()`를 부른다
- 기권하는 색(`stone`)을 화면이 보낸다. 실시간 대전에서는 서버가 정한 접속자의 색을 쓴다
- 3-3 금지: #158
