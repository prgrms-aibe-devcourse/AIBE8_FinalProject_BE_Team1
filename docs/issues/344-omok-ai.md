# #344 오목 AI 대전

- 이슈: #344 · 담당: 영서 · 작성일: 2026-12-23

## 한 줄 요약

사람 매칭과 따로, 기다리지 않고 중수 AI와 바로 두는 AI 대전(연습)을 만든다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 메시지 | `{"type":"MATCH_AI"}` — AI 대전(연습)을 시작한다. 응답은 사람 매칭과 같은 MATCHED |
| 새 클래스 | `OmokAi` — 네 수 앞까지 읽고 둘 자리를 고른다 |
| 새 클래스 | `OmokPatternTable` · `OmokPattern` — 한 줄의 모양(5, 열린 4, 열린 3 …)과 점수 |
| 새 클래스 | `OmokAiScheduler` — 1초마다 AI 차례인 판에 한 수 둔다 |
| 바뀐 것 | `OmokBoardResult.isRecordable()` — AI와 둔 판은 전적·점수·연승에 남기지 않는다 |
| 바뀐 것 | `OmokBoardPublisher.publishAll()` — `OmokTimeoutScheduler`에 있던 "여러 판 보내기"를 옮겨 두 스케줄러가 같이 쓴다 |

서버가 보내는 메시지 형식(MATCHED · BOARD · RESUMED)은 그대로다. 상대 닉네임이 "오목 AI"로 간다.

## 흐름

```
MATCH_AI → OmokMatchService.matchWithAi()
          ① 대국 중이면 ERROR OMOK_ALREADY_PLAYING_EXCEPTION
          ② 사람 매칭을 기다리는 중이면 ERROR OMOK_ALREADY_WAITING_EXCEPTION
          ③ 판을 만든다 (회원 흑, AI 백)
     → 회원에게 MATCHED

1초마다 OmokAiScheduler.moveAi()
     → OmokBattleService.moveAi()
          ① AI 차례이고 1초가 지난 판만
          ② OmokAi.chooseMove()로 자리를 골라 둔다
     → 회원에게 BOARD (끝난 판이어도 전적에는 남기지 않는다)

UNDO_REQUEST → AI가 바로 수락 → 마지막 수가 빠진 BOARD
```

## 핵심 메서드

### `OmokAi.chooseMove()`

- 하는 일: 좋아 보이는 자리 8곳을 네 수 앞까지 읽고(알파-베타: 볼 필요 없는 수를 건너뛰는 탐색), 점수가 비슷한 상위 3곳 중 하나를 무작위로 고른다
- 왜: 더 깊이 읽으면 사람이 이기기 어렵고, 늘 가장 좋은 수만 두면 판이 매번 똑같다. 승패가 정해진 수는 무작위로 고르지 않는다

```java
private static final int SEARCH_DEPTH = 4;
private static final int CANDIDATE_COUNT = 8;
private static final int SIMILAR_SCORE_GAP = 800;
```

### `OmokPatternTable.patternAt()`

- 하는 일: 돌을 놓을 칸의 양쪽 5칸씩을 보고 줄의 모양을 알려 준다
- 왜: 한 수를 고를 때 아주 많이 물어서 가능한 모양 59,049가지를 미리 계산해 둔다. 5칸까지 봐야 정확히 5개인지(장목이 아닌지) 안다

### `OmokMatchService.matchWithAi()`

- 하는 일: 줄에 서지 않고 바로 AI와 두는 판을 만든다
- 왜: 사람을 기다리는 사람이 원치 않게 AI와 붙지 않도록 매칭과 나눴다. `match()`와 같은 잠금을 써서 한 회원에게 판이 두 개 생기지 않는다

## 헷갈리기 쉬운 것

- AI의 회원 번호는 0(`OmokGame.AI_MEMBER_ID`)이다. 회원 번호는 1부터라 겹치지 않는다. 여러 판을 동시에 두므로 "대국 중" 기록은 남기지 않는다.

## 확인 결과

- 한 수 앞만 보는 단순 AI(흑)와 100판: 60승 39패 1무. 한 수 계산은 최대 약 26ms
- 서버를 띄워 WebSocket으로 한 판: MATCH_AI를 보내자 바로 MATCHED, 무르기 수락, 10수에 AI 승리, `omok_record` · `omok_stat` 0건

## 한계·다음 이슈

- 프론트에 `MATCH_AI`를 보내는 [AI 대전(연습)] 버튼이 필요하다. 사람 매칭을 기다리는 중이면 `CANCEL`을 먼저 보낸다.
- 사람을 상대로 한 승률은 재지 않았다. 난이도는 `SEARCH_DEPTH`로 조절한다.
- 무르기는 상대가 두기 전에만 된다. AI는 1~2초 만에 둬서 요청할 틈이 짧다.
- 티어별 난이도는 없다.
