# #153 오목 규칙 (돌 놓기·5목 판정·무르기·기권)

- 이슈: #153 · 담당: 영서 · 작성일: 2026-12-14

## 한 줄 요약

오목 한 판의 규칙(돌 놓기, 5목 판정, 무르기, 기권)을 스프링 없는 객체 두 개로 만들었다. API는 다음 이슈(#154~#156)에서 붙인다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `OmokBoard` — 15×15 바둑판. 판 밖·빈칸 확인, 돌 놓기·빼기, 방금 놓은 돌로 정확히 5개 이어졌는지 찾기 |
| 새 클래스 | `OmokGame` — 오목 한 판(심판). 차례·끝난 판 확인, 승패 기록, 무르기, 기권 |
| 새 enum | `Stone` (BLACK·WHITE), `GameStatus` (PLAYING·BLACK_WIN·WHITE_WIN·DRAW) |
| 새 record | `Position` — 판 위의 한 점 (row, col) |
| 바뀐 것 | `ErrorCode` — 게임 구역에 오목 예외 5개 |

시제품(`omok-game`)에서 옮겼다. 시제품의 `model` 패키지는 팀 규칙에 없어서 `service`(규칙 객체)·`enums`·`dto`로 나눴다.

## 흐름

```
OmokGame.place(흑, 7, 7)
     ① 끝난 판인가?   → OMOK_GAME_OVER_EXCEPTION (409)
     ② 내 차례인가?   → OMOK_NOT_YOUR_TURN_EXCEPTION (409)
     ③ 판 안인가?     → OMOK_OUT_OF_BOARD_EXCEPTION (400)
     ④ 빈칸인가?      → OMOK_ALREADY_PLACED_EXCEPTION (409)
     ⑤ 돌 놓기 + 둔 순서(moves)에 추가
     ⑥ OmokBoard.findWinLine(7, 7)
          정확히 5개 → status = BLACK_WIN (차례는 넘기지 않음)
          판이 꽉 참 → status = DRAW
     ⑦ 차례 넘기기
```

## 핵심 메서드

### `OmokBoard.findWinLine()`

- 하는 일: 방금 놓은 돌을 지나는 4줄(가로·세로·대각선 2개)을 양쪽으로 세서, 정확히 5개인 줄의 좌표를 돌려준다. 없으면 빈 목록
- 왜: 새로 생기는 오목은 반드시 방금 놓은 돌을 지나므로 판 전체를 볼 필요가 없다. 한쪽만 세면 `●●_●●`의 가운데를 채운 경우를 놓쳐서 반대 방향을 같이 센다

```java
line.add(new Position(row, col));
line.addAll(collectSame(stone, row, col, direction[0], direction[1]));
line.addAll(collectSame(stone, row, col, -direction[0], -direction[1]));
if (line.size() == WIN_COUNT) return line;
```

`collectSame`은 판 밖·다른 색·빈칸을 만나면 멈춘다. 이어진 돌을 끊길 때까지 모두 모으므로 `line` 크기가 곧 이어진 개수다. 6개 이상(장목)은 `==`라서 이기지 않는다.

### `OmokGame.undo()`

- 하는 일: 마지막 한 수를 뺀다. 이긴 수를 물러도 되고, 그러면 다시 진행 중이 된다
- 왜: 이긴 순간에는 차례가 넘어가지 않았으므로, 진행 중일 때만 차례를 되돌린다. 기권으로 끝난 판은 무를 수 없다

```java
Position last = moves.removeLast();
if (status == GameStatus.PLAYING) {
    turn = turn.opposite();
}
```

### `OmokGame.resign()`

- 하는 일: 기권한 쪽의 상대를 승리로 하고 `resigned = true`
- 왜: `BLACK_WIN`만으로는 "승리"와 "기권승"을 구분할 수 없어서 따로 기록한다

## 헷갈리기 쉬운 것

- 규칙 객체는 `@Service`가 아니다. `new OmokGame("id")`로 만드는 평범한 객체라서 테스트에 스프링이 필요 없다 (`OmokGameTest`)
- 시제품은 자유룰(6목도 승리)이었지만, 흔히 두는 규칙에 맞춰 정확히 5개만 이기게 바꿨다 (`육목은_이기지_않는다`)

## 한계·다음 이슈

- 판 보관(메모리)과 새 판·판 보기 API: #154
- 돌 두기 API, 한 판씩 잠금: #155
- 무르기·기권 API: #156. 지금은 바로 무르고, 실시간 대전에서는 상대가 허락할 때만 무르도록 바꾼다
- 3-3 금지: 오목 API·화면을 완성한 뒤 #158
- 누가 두는지(`stone`)를 밖에서 받는다. 실시간 대전에서는 서버가 접속자에게 정한 색을 넣는다
