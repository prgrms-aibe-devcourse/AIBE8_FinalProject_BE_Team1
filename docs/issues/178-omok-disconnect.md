# #178 오목 대전 연결 끊김 처리

- 이슈: #178 · 담당: 영서 · 작성일: 2026-12-21

## 한 줄 요약

대국 중에 연결이 끊기면 30초 동안 기다린다. 그 안에 다시 접속하면 판 전체를 받아 이어서 두고, 넘기면 상대가 이긴다. 끝난 판에 대한 거절 코드도 `OMOK_NOT_PLAYING_EXCEPTION` 하나로 합쳤다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 메시지 | 서버 → 다시 접속한 사람 `RESUMED` — 내 색(`stone`), 두 대국자(`black`, `white`), 판 전체(`game`) |
| 판 응답 | `OmokGameResponse`에 `reconnectDeadlines`(끊긴 색 → 다시 접속할 시각), `disconnected`(연결 끊김으로 끝났는지) 추가 |
| 새 클래스 | `OmokResumeResult`(RESUMED에 담을 것), `OmokSocketResumeResponse`(RESUMED 모양) |
| 바뀐 것 | `OmokGame` — `disconnect()`·`reconnect()`·`leaveIfReconnectExpired()`, 끝난 판 확인을 `requirePlaying()` 하나로 |
| 바뀐 것 | `OmokBattleService` — `disconnect()`·`reconnect()`·`resumeOf()`, 스케줄러가 연결 끊김도 처리 |
| 바뀐 것 | `OmokWebSocketHandler` — 접속·끊김 때 판에 알리고, `connectionLock`으로 둘을 한 번에 하나씩 |
| 에러 | `OMOK_GAME_OVER_EXCEPTION` 삭제 → `OMOK_NOT_PLAYING_EXCEPTION` |

## 흐름

```
마지막 연결이 끊김 → OmokWebSocketHandler.afterConnectionClosed()
     → synchronized (connectionLock)
          ① 연결 목록에서 뺀다. 남은 연결(새 탭)이 있으면 여기서 끝
          ② OmokBattleService.disconnect() → 판 잠금 → OmokGame.disconnect()
               reconnectDeadlines에 "지금 + 30초". 대국 중이 아니면 빈 값
     → 잠금 밖에서 대기 줄에서 뺀다 (#193)
     → 두 사람에게 BOARD (끊긴 사람은 연결이 없어 상대만 받는다)

30초 안에 다시 접속 → afterConnectionEstablished()
     → synchronized (connectionLock)
          ① 연결 목록에 넣는다
          ② OmokBattleService.reconnect() → OmokGame.reconnect(): reconnectDeadlines에서 뺀다
     → 잠금 밖에서 두 사람에게 BOARD
     → resumeOf(): 닉네임·전적 조회 (DB) → 접속한 사람에게 RESUMED

30초가 지남 → OmokTimeoutScheduler (1초마다)
     → OmokBattleService.timeOutExpiredGames()
          판 잠금 → leaveIfReconnectExpired() 먼저, 아니면 timeOutIfExpired()
          끊긴 사람이 진다 (disconnected: true) → 전적 저장 → 두 사람에게 BOARD
```

- 상대는 기다리는 동안 계속 둘 수 있다. 끊긴 사람의 한 수 시간도 그대로 흐른다.
- 끝난 판에 두기·기권·무르기를 보내면 `OMOK_NOT_PLAYING_EXCEPTION`(409)이다. 대국 중 기록이 지워진 뒤든, 판을 기다리는 사이 끝났든 같다.

## 핵심 메서드

### `OmokWebSocketHandler.afterConnectionClosed()` / `afterConnectionEstablished()`

- 하는 일: 연결 목록 바꾸기와 판의 끊김 표시를 `connectionLock` 하나로 묶는다
- 왜: 잠그지 않으면 옛 연결이 "남은 연결 없음"을 본 직후 새 연결이 접속을 마치고, 그 뒤에 끊김이 적힌다. 그러면 접속해 있는 사람이 30초 뒤에 진다
- 왜 DB 조회·보내기·대기 취소는 잠금 밖인가: 느린 DB나 연결 하나가 모든 회원의 접속·끊김을 붙잡지 않게. 대기 취소는 매칭과 같은 잠금이고, 매칭은 그 잠금 안에서 DB를 읽는다
- 왜 BOARD를 RESUMED보다 먼저 보내나: 닉네임·전적 조회(DB)가 실패해도 상대는 기다림이 끝난 판을 받는다

```java
synchronized (connectionLock) {
    omokSessionRepository.save(memberId, session);
    resumed = omokBattleService.reconnect(memberId);
}
```

### `OmokGame.disconnect()` / `leaveIfReconnectExpired()`

- 하는 일: 끊긴 색에 다시 접속할 시각을 적고, 그 시각이 지나면 그 색이 진다
- 왜 `putIfAbsent`: 이미 기다리는 중에 또 끊겨도 시각을 늦추지 않는다
- 왜 둘 다 끊기면 먼저 끊긴 사람이 지나: 다시 접속할 시각이 이른 색이 먼저 지났기 때문이다

```java
if (reconnectDeadlines.putIfAbsent(stone, now.plus(RECONNECT_TIME)) == null) {
    version++;
}
```

### `OmokBattleService.timeOutExpiredGames()`

- 하는 일: 마감이 지난 판을 처리한다. 연결 끊김을 한 수 시간 초과보다 먼저 본다
- 왜: 끊긴 사람의 한 수 마감도 같이 지났으면, 결과를 "시간승"이 아니라 "연결 끊김승"으로 보여 주기 위해서

```java
if (game.leaveIfReconnectExpired(now) || game.timeOutIfExpired(now)) {
    endIfOver(game);
    changed.add(toResult(game));
}
```

### `OmokGame.requirePlaying()`

- 하는 일: 판을 바꾸는 모든 동작(두기·기권·무르기 요청·수락·거절·끊김)이 끝난 판이면 `OMOK_NOT_PLAYING_EXCEPTION`을 던진다
- 왜: 전에는 같은 "끝난 판"이 타이밍에 따라 `NOT_PLAYING`, `GAME_OVER`, `UNDO_NOT_REQUESTED`로 갈렸다. 화면은 이 셋을 모두 "판이 끝났다"로 다뤄야 했다

## 한계·다음 이슈

- 다시 접속한 사람은 같은 판을 BOARD와 RESUMED로 두 번 받는다. 그사이 상대가 두면 RESUMED의 판이 더 옛것일 수 있어서, 화면은 RESUMED에서도 번호(`version`)를 비교해 옛 판을 버린다
- 끊긴 사이 판이 끝났으면, 다시 접속해도 RESUMED가 오지 않는다 (대국 중 기록이 지워져서). 끝난 결과는 전적에서 본다
- 연결 목록이 메모리에 있어서 서버가 한 대일 때만 통한다 (#174와 같은 한계)
- 화면(RESUMED 받기, 상대 끊김 표시, 자동 다시 연결)은 FE 이슈
