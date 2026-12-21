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
| 바뀐 것 | `OmokBoardPublisher`(새 클래스) — 핸들러와 시간 초과 스케줄러가 바뀐 판을 이것으로 보낸다. 끝난 판이면 보내기 전에 판 잠금 밖에서 전적을 남긴다. `OmokMatchService.match` — 판을 만들기 전에 두 사람의 닉네임·전적을 찾아 `OmokMatchResult`로 돌려준다. 판 번호를 8자리로 자르지 않고 UUID 전체로 만든다 (전적에 unique로 영구히 남아서, 8자리면 1만 판쯤에서 1% 확률로 겹쳐 그 판의 전적이 빠진다). `MemberService.findNicknames` — 여러 회원 닉네임을 한 번에 |

## 흐름

```
돌 두기·기권·무르기 → OmokBattleService.changeGame (판 잠금 안: 바꾸기, 끝났으면 대국 중 기록 지우기, 판 스냅숏)
시간 초과          → OmokBattleService.timeOutExpiredGames (같은 판 잠금)
     → OmokBoardPublisher.publish(result) (판 잠금 밖)
          끝난 판(result.isOver())이면 GameRecordService.save(result) — 두는 중인 판은 DB를 건드리지 않는다
          → 두 사람에게 BOARD (저장이 먼저라 화면이 바로 전적을 다시 받아도 들어가 있다)
          저장이 실패해도 BOARD는 보내고 저장 실패를 던진다. 보내기도 실패하면 보내기 실패에 저장 실패를 함께 담는다
     → 스케줄러는 판마다 실패를 모아 나머지 판을 다 처리한 뒤 던진다

MATCH 두 명 → OmokMatchService.match (매칭 잠금 안)
     → 기다리는 흑과 누른 백의 GameRecordService.getPlayer: 승·패·무 한 번에 세기 + MemberService.findNicknames
        실패하면 판을 만들지 않고 흑은 줄에 그대로 둔다 (백의 연결은 Spring 기본 처리로 닫힌다)
     → 판 만들기 → OmokMatchResult(game, black, white) → OmokSocketSender.sendMatched
```

## 핵심 메서드

### `GameRecordRepository.countByMemberId()`

- 하는 일: 흑으로 이긴 판 + 백으로 이긴 판을 승, 반대를 패, `DRAW`를 무로 한 번의 조회로 센다
- 왜 결과(`status`)를 저장하나: 이긴 회원 번호를 두면 무승부가 `null`이 된다. 판 결과를 그대로 두면 null이 없다

### `OmokBoardPublisher.publish()`

- 끝난 판(`BLACK_WIN`·`WHITE_WIN`·`DRAW`)만 남긴다. 두는 중인 판은 트랜잭션도 열지 않는다. `GameRecord`도 두는 중인 판은 받지 않는다
- 판마다 한 번만 남는 이유: 끝나면 `OmokBattleService.endIfOver`가 두 회원의 대국 중 기록을 지워서, 같은 판을 다시 바꿀 길(돌 두기·기권)이 없다. 시간 초과 스케줄러도 끝난 판은 건드리지 않는다. 그래서 판을 끝낸 결과는 한 번만 나온다. `game_id` unique가 한 번 더 막는다
- 왜 판 잠금 밖에서 남기나: 잠금 안에서 DB에 쓰다 실패하면 끝난 판을 누구에게도 보내지 못했다(판은 이미 끝나 다시 보낼 길이 없다). 스케줄러에서는 같은 회차에 바뀐 다른 판들까지 못 보냈다. DB가 느려도 판 잠금을 오래 잡지 않는다

### `OmokMatchService.match()`

- 판을 만든 뒤 두 사람의 전적을 찾다가 실패하면, 아무도 모르는 판이 흑의 시간 초과로 끝나 전적에 남는다. 그래서 매칭 잠금 안에서 판을 만들기 전에 찾는다. 실패하면 판도 없고 줄도 그대로다
- 대가: DB가 느리면 그동안 다른 사람의 매칭과, 같은 잠금을 쓰는 대기 취소(연결 끊김 처리 포함)도 기다린다 (판 잠금은 아니라 대국 중인 판은 영향 없음)

### `MemberService.findNicknames()`

- 탈퇴했거나 없는 회원은 맵에 넣지 않는다. 그래서 탈퇴한 상대의 `nickname`·`opponentNickname`은 `null`로 내려간다

## 확인

- `./gradlew build --rerun-tasks` 통과
- 일부러 틀리게 바꿔 보기: 저장 호출 지우기 → 4개 실패, 백 승을 흑 승으로 세기 → 3개 실패, 탈퇴 회원 거르기 지우기 → 2개 실패
- 검증 뒤 보강 (각각 바꾸면 해당 테스트 실패): 두는 중인 판도 저장하기, 저장 실패 시 BOARD 안 보내기, 보내기 실패가 저장 실패를 가리기, 저장 실패 삼키기, 보낸 뒤 저장하기, 스케줄러에서 저장 실패를 판마다 가두지 않기, 전적 조회 전에 줄에서 빼기, `GameRecord`의 두는 중인 판 거르기 빼기, 무승부 집계 0으로, 백 승리 조건 빼기
- 로컬 서버에서 두 계정으로 WebSocket 접속 → MATCH → 한 수 → 기권: `MATCHED`에 두 닉네임·전적, 끝난 뒤 `GET /api/games/records/me`가 흑 0승 1패 / 백 1승 0패, 다시 MATCH하면 `MATCHED`에 그 전적이 실린다, 비로그인 401. `game_record`에는 끝난 판 한 줄만 있고 진행 중인 판은 없다 (검증 뒤 수정을 반영한 코드로 다시 실행)
- 판 번호를 UUID 전체로 바꾼 뒤 같은 실행을 다시 해 `gameId`가 36자 UUID로 오가고 `game_record`에 그대로 한 줄 남는 것을 확인. 판 번호를 다시 8자리로 자르면 `판_번호는_자르지_않은_UUID다`가 실패

## 한계·다음 이슈

- 이 PR 전에 둔 판은 남아 있지 않아 모두 0승 0패에서 시작한다
- 전적 저장이 실패한 판은 BOARD는 가지만 전적에는 남지 않는다 (다시 남기는 장치 없음). 실패 예외 메시지에 판 번호·흑·백·결과·수 개수를 담아, 로그를 보고 손으로 다시 남길 수 있다
- DB 장애로 저장·조회가 실패하면 그 요청을 보낸 사람의 연결은 Spring 기본 처리로 닫힌다 (끝난 판의 BOARD는 받은 뒤). 화면은 다시 접속해야 한다
- `game_record`는 지금 오목만 담는다. 다른 미니게임이 생기면 게임 종류 칸이 필요하다
- 프로필 이미지(기본 캐릭터·등록)는 다음 이슈
