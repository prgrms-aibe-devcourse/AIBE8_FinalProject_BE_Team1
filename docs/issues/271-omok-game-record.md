# #271 오목 전적 저장과 닉네임·전적 보여 주기

- 이슈: #271 · 담당: 영서 · 작성일: 2026-12-21

## 한 줄 요약

끝난 오목 판을 `game_record`에 남기고, 매칭될 때 두 사람의 닉네임·전적을, `GET /api/games/records/me`로 내 전적과 최근 5판을 준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 테이블 | `game_record` (판 번호 unique, 흑·백 회원, 결과 `BLACK_WIN`/`WHITE_WIN`/`DRAW`, 수 개수). `V20261221_1800__create_game_record.sql` |
| API | `GET /api/games/records/me` — `{ me: { nickname, wins, losses, draws }, recentGames: [{ gameId, opponentNickname, result, moveCount, endedAt }] }` |
| 메시지 | `MATCHED`에 `black`, `white` (`{ nickname, wins, losses, draws }`). 이 판을 두기 전 기준 |
| 새 클래스 | `GameRecord`, `GameRecordRepository`, `GameRecordService`, `GameRecordMapper`, `GameRecordController(Docs)`, `GameResult` |
| 바뀐 것 | `OmokBattleService.endIfOver` — 끝난 판을 전적에 남긴다. `MemberService.findNicknames` — 여러 회원 닉네임을 한 번에 |

## 흐름

```
돌 두기·기권·무르기·시간 초과 → OmokBattleService.changeGame / timeOutExpiredGames
     → endIfOver(game): 끝났으면 대국 중 기록 지우기 + GameRecordService.save(game)
     → 두 사람에게 BOARD (저장이 끝난 뒤라 화면이 바로 전적을 다시 받아도 들어가 있다)

MATCH 두 명 → OmokWebSocketHandler
     → GameRecordService.getPlayer(흑), getPlayer(백): 승·패·무 한 번에 세기 + MemberService.findNicknames
     → OmokSocketSender.sendMatched(game, black, white)
```

## 핵심 메서드

### `GameRecordRepository.countByMemberId()`

- 하는 일: 흑으로 이긴 판 + 백으로 이긴 판을 승, 반대를 패, `DRAW`를 무로 한 번의 조회로 센다
- 왜 결과(`status`)를 저장하나: 이긴 회원 번호를 두면 무승부가 `null`이 된다. 판 결과를 그대로 두면 null이 없다

### `OmokBattleService.endIfOver()`

- 판마다 한 번만 남는 이유: 끝나면 두 회원의 대국 중 기록을 지워서, 같은 판을 다시 바꿀 길(돌 두기·기권)이 없다. 시간 초과 스케줄러도 끝난 판은 건드리지 않는다. `game_id` unique가 한 번 더 막는다

### `MemberService.findNicknames()`

- 탈퇴했거나 없는 회원은 맵에 넣지 않는다. 그래서 탈퇴한 상대의 `nickname`·`opponentNickname`은 `null`로 내려간다

## 확인

- `./gradlew build --rerun-tasks` 통과 (테스트 759개, 실패 0)
- 일부러 틀리게 바꿔 보기: 저장 호출 지우기 → 4개 실패, 백 승을 흑 승으로 세기 → 3개 실패, 탈퇴 회원 거르기 지우기 → 2개 실패
- 로컬 서버에서 두 계정으로 WebSocket 접속 → MATCH → 기권: `MATCHED`에 두 닉네임·전적, 끝난 뒤 `GET /api/games/records/me`가 흑 0승 1패 / 백 1승 0패, 비로그인 401

## 한계·다음 이슈

- 이 PR 전에 둔 판은 남아 있지 않아 모두 0승 0패에서 시작한다
- `game_record`는 지금 오목만 담는다. 다른 미니게임이 생기면 게임 종류 칸이 필요하다
- 프로필 이미지(기본 캐릭터·등록)는 다음 이슈
