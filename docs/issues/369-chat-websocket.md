# #369 익명 전체 채팅 새 메시지 WebSocket 전달

- 이슈: #369 · 담당: 현정 · 작성일: 2026-12-24

## 한 줄 요약

저장된 채팅 메시지를 접속한 모두에게 WebSocket으로 바로 보낸다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| WebSocket | `/api/public/chat/ws` — 비로그인도 연결한다. 받기만 한다 |
| 새 클래스 | `ChatWebSocketConfig` — 주소와 허용할 프런트 주소 등록 |
| 새 클래스 | `ChatWebSocketHandler` — 연결 목록 관리와 전달 |
| 새 클래스 | `ChatPingScheduler` — 30초마다 ping |
| 바뀐 것 | `ChatController` — 저장이 끝나면 메시지를 전달한다 |
| 바뀐 것 | `build.gradle` — 테스트의 DB 연결을 1개부터 잡는다 |

## 흐름

```
/api/public/chat/ws 연결
     (허용하지 않은 주소면 403)
     → ChatWebSocketHandler가 연결을 목록에 넣는다. 끊기면 뺀다

POST /api/chat/messages → ChatController.createMessage()
     → ChatMessageService.createMessage()
          (거절하거나 저장에 실패하면 여기서 끝난다)
     → ChatWebSocketHandler.broadcast()
          ① 메시지를 JSON으로 바꾼다
          ② 연결마다 가상 스레드를 하나씩 만들어 보낸다
          ③ 전송에 실패한 연결은 닫고 목록에서 뺀다
     → 201 (전달이 끝나기를 기다리지 않는다)
```

## 핵심 메서드

### `ChatWebSocketHandler.broadcast()`

- 하는 일: 접속한 모두에게 메시지를 보낸다.
- 왜: 서비스의 트랜잭션이 끝난 뒤 컨트롤러가 부르므로 저장된 메시지만 나간다.
- 왜: 연결마다 따로 보내야 느린 연결 하나가 나머지를 막지 않는다.

```java
for (WebSocketSession session : sessions.values()) {
    Thread.startVirtualThread(() -> send(session, message));
}
```

## 다른 사람이 쓰는 법

- 받는 JSON은 메시지 보내기 응답과 같다. `id` · `nickname` · `content` · `createdAt`이 있다.
- 거의 동시에 온 메시지는 도착 순서가 바뀔 수 있다. 화면은 `id` 순서로 그린다.
- 보낸 사람도 자기 메시지를 받는다. 같은 `id`는 한 번만 그린다.
- 연결이 끊긴 동안의 메시지는 다시 보내지 않는다. 다시 연결한 뒤 조회 API로 가져온다.

## 헷갈리기 쉬운 것

- `@EnableWebSocket`은 `global`의 `WebSocketConfig`에 이미 있다. 채팅 설정에는 다시 붙이지 않는다.
- `ConcurrentWebSocketSessionDecorator`: 한 연결에 여러 스레드가 보내도 차례대로 보낸다. 전송이 5초 넘게 막힌 연결은 다음에 보낼 때 닫는다.
- `minimum-idle`: 쓰지 않아도 유지하는 DB 연결 수다. 기본값 10이면 테스트가 띄운 서버들이 MySQL 한도 151개를 넘는다.

## 한계·다음 이슈

- 연결 목록이 서버 메모리에 있다. 서버를 늘리면 Redis 같은 공용 통로가 필요하다.
- 동시 연결 개수는 제한하지 않는다.
- 운영 서버의 프록시가 이 주소의 WebSocket을 통과시키는지 배포할 때 확인해야 한다.
- 금칙어 별표 처리와 7일 지난 메시지 삭제와 프런트 연결은 다음 이슈에서 만든다.
