# #258 오목 혼자 두기 제거

- 이슈: #258 · 담당: 영서 · 작성일: 2026-12-21

## 한 줄 요약

오목은 매칭 대전만 남긴다. 로그인 없이 판 번호로 두던 혼자 두기 REST(`/api/public/omok/games/**`)와 그 코드를 지웠다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 삭제 | `OmokController`·`OmokControllerDocs`·`OmokService`·`MoveRequest`·`ResignRequest` — 혼자 두기 API 5개 (새 판, 판 보기, 돌 두기, 무르기, 기권) |
| 삭제 | `OmokGame`의 혼자 두기 생성자 `OmokGame(id)`, 시각 없는 `place(stone, row, col)`, 바로 무르는 `undo()`, 색으로 하는 `resign(stone)`, 대전 판을 거절하던 `requireSolo()` |
| 삭제 | REST 테스트 4개 파일 (`OmokControllerTest`·`PlaceStoneTest`·`UndoResignTest`·`BattleGameRestTest`), 혼자 두기 규칙 테스트 |
| 바뀐 것 | `OmokGameTest` — 5목·6목·차례·판 밖 같은 판 규칙 테스트는 대전 판(시각 있는 `place`)으로 그대로 둔다 |

## 흐름

```
이제 오목의 입구는 WebSocket(/ws) 하나다
화면 → MATCH / MOVE / RESIGN / UNDO_REQUEST·UNDO_ACCEPT·UNDO_REJECT
     → OmokWebSocketHandler → OmokMatchService / OmokBattleService → OmokGame
     → MATCHED / BOARD / ERROR
POST·GET /api/public/omok/games/** → 404 (경로 없음)
```

## 핵심 메서드

### `OmokGame`

- 남은 공개 메서드는 모두 대전용이다: `place(stone, row, col, now)`, `timeOutIfExpired(now)`, `requestUndo`·`acceptUndo`·`rejectUndo`, `resignBy(memberId)`, `stoneOf(memberId)`
- 왜 지웠나: 혼자 두기는 로그인 없이 판 번호만으로 부를 수 있어서, 대전 판을 막는 `requireSolo()`를 메서드마다 붙여야 했다 (#177에서 그 길로 승패가 뒤집혔다). 길이 하나면 막을 것도 없다
- 판 규칙(5목 판정·차례·빈칸·판 밖)은 `placeStone()`에 그대로 있고 테스트도 그대로 돈다

```java
// 만든 시각부터 흑의 첫 수 시간을 센다
public OmokGame(String id, Long blackMemberId, Long whiteMemberId, Instant now) {
```

## 한계·다음 이슈

- 프론트는 FE #172에서 혼자 두기 REST 호출을 지우고 매칭 대전으로 바꿨다. **FE #172가 먼저 배포돼야 한다.** 이 PR만 먼저 나가면 지금 오목 화면이 404를 받는다
- 대국 중 연결 끊김·새로고침 뒤 판 다시 받기는 #178
