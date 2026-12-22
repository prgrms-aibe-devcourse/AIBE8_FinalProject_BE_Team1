# #302 오목 연결 끊김 3초 뒤 패배

- 이슈: #302 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

대국 중 연결이 끊긴 사람을 30초가 아니라 3초만 기다린다. 새로고침은 살리고, 브라우저를 끄거나 연결을 끊으면 곧바로 진다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `OmokGame.RECONNECT_TIME` — 30초 → 3초 |
| 테스트 | `OmokGameTest`, `OmokBattleServiceTest` — 30초를 전제로 한 시각을 3초에 맞춤 |

흐름과 메서드는 #178(`docs/issues/178-omok-disconnect.md`) 그대로다. 기다리는 시간만 바뀌었다.

## 흐름

```
마지막 연결이 끊김 → OmokWebSocketHandler.afterConnectionClosed()
     → OmokGame.disconnect(): reconnectDeadlines에 "지금 + 3초"
3초 안에 다시 접속 (새로고침) → afterConnectionEstablished()
     → OmokGame.reconnect(): 기다리기를 멈추고 RESUMED로 이어서 둔다
3초가 지남 → OmokTimeoutScheduler (1초마다)
     → OmokGame.leaveIfReconnectExpired(): 상대가 이기고 disconnected = true
     → 전적에 남긴다 (다른 패배와 같은 OmokBoardPublisher 길)
```

- 탭을 여러 개 열었으면 지금처럼 연결이 하나도 남지 않았을 때만 끊긴 것으로 본다.
- 스케줄러가 1초마다 확인하므로 실제로는 끊기고 3~4초 뒤에 진다.

## 핵심 메서드

### `OmokGame.RECONNECT_TIME`

- 하는 일: 끊긴 사람이 다시 접속해야 하는 시간
- 왜: 0초로 하면 새로고침 한 번에도 진다. 새로고침은 1초 안팎에 다시 접속하므로 3초면 충분하고, 브라우저를 끈 사람을 상대가 30초씩 기다리지 않는다

```java
public static final Duration RECONNECT_TIME = Duration.ofSeconds(3);
```

## 실제로 확인한 것

서버를 띄우고 회원 둘로 대국을 시작해 Node WebSocket으로 확인했다.

```
[+0.90s] A 연결 끊음 (브라우저 닫기)
[+4.84s] B가 받은 끝난 판 {"type":"BOARD", ... "status":"WHITE_WIN", ... "disconnected":true}

[+0.63s] A 연결 끊음 (새로고침)
[+1.64s] A 다시 접속
[+1.69s] A가 받은 RESUMED {"type":"RESUMED","stone":"BLACK", ... "status":"PLAYING" ...}
[+5.69s] 4초 뒤 B가 마지막으로 받은 판 상태 PLAYING
```

## 한계·다음 이슈

- 3초 안의 순간 끊김(지하철 등)도 바로 진다. 너무 빡빡하면 이 값만 바꾸면 된다
- 화면은 `reconnectDeadlines`로 남은 시간을 세므로 따로 고칠 것은 없지만, "30초" 같은 문구가 있으면 FE에서 바꿔야 한다
- 점수·연승 반영은 #303
