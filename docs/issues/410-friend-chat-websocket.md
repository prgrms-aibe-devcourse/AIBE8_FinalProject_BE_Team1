# #410 친구와 1:1 채팅 새 메시지 WebSocket 전달

- 이슈: #410 · 담당: 현정 · 작성일: 2026-12-29

## 한 줄 요약

저장된 1:1 메시지를 대화하는 두 회원의 모든 연결에 WebSocket으로 바로 보낸다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| WebSocket | `/api/chat/friends/ws?token=` — 로그인한 회원만 연결한다. 받기만 한다 |
| 새 클래스 | `FriendChatWebSocketHandler` — 두 회원에게 전달하고 오래된 연결을 닫는다 |
| 새 클래스 | `ChatSessions` — 연결 목록과 보내기. 전체 채팅과 1:1 채팅이 각각 하나씩 쓴다 |
| 바뀐 것 | `ChatRoomMessageResponse` — 받는 회원 번호 `receiverId` 추가 |
| 바뀐 것 | `ChatRoomController` — 저장이 끝나면 메시지를 전달한다 |
| 바뀐 것 | `ChatPingScheduler` — 1:1 채팅 연결에도 30초마다 ping |
| 바뀐 것 | `SecurityConfig` — 1:1 채팅 WebSocket 주소를 허용 목록에 추가 |

## 흐름

```
/api/chat/friends/ws?token=... 연결
     → OmokHandshakeInterceptor가 토큰을 확인한다
          (없거나 틀리면 401)
     → FriendChatWebSocketHandler가 닫을 시각을 저장하고 연결을 목록에 넣는다

POST /api/chat/friends/{memberId}/messages → ChatRoomController.createMessage()
     → ChatRoomService.createMessage()
          (거절하거나 저장에 실패하면 여기서 끝난다)
     → FriendChatWebSocketHandler.sendToParticipants()
          ① 메시지를 JSON으로 바꾼다
          ② 보낸 회원과 받는 회원의 연결만 고른다
          ③ 연결마다 가상 스레드로 따로 보낸다
     → 201 (전달이 끝나기를 기다리지 않는다)

30초마다 → ChatPingScheduler → FriendChatWebSocketHandler.pingAll()
          ① 연결한 지 15분이 지난 연결을 닫는다
          ② 남은 연결에 ping을 보낸다
```

## 핵심 메서드

### `ChatSessions.sendToMembers()`

- 하는 일: 넘겨받은 회원의 연결에만 메시지를 보낸다.
- 왜: 연결할 때 저장한 `memberId`로 골라야 다른 회원에게 가지 않는다.

```java
sessions.values().stream()
        .filter(session -> memberIds.contains(session.getAttributes().get("memberId")))
        .forEach(session -> startSending(session, message));
```

### `FriendChatWebSocketHandler.pingAll()`

- 하는 일: 토큰 유효 시간이 지난 연결을 닫고 나머지에 ping을 보낸다.
- 왜: 토큰은 연결할 때만 확인한다. 닫지 않으면 비밀번호를 바꿔 로그아웃된 기기가 새 메시지를 계속 받는다.

```java
sessions.closeIf(this::isExpired);
sessions.sendToAll(new PingMessage());
```

## 다른 사람이 쓰는 법

- 받는 JSON은 메시지 보내기 응답과 같다. `id` · `senderId` · `receiverId` · `nickname` · `content` · `createdAt`이 있다.
- `senderId`가 내 번호면 `receiverId`가 친구다. 아니면 `senderId`가 친구다.
- 보낸 사람도 자기 메시지를 받는다. 같은 `id`는 한 번만 그린다.
- 거의 동시에 온 메시지는 도착 순서가 바뀔 수 있다. 화면은 `id` 순서로 그린다.
- 15분마다 종료 코드 1008로 연결이 닫힌다. 새 토큰을 받아 다시 연결한다.
- 연결이 끊긴 동안의 메시지는 다시 보내지 않는다. 다시 연결한 뒤 조회 API로 가져온다.

## 헷갈리기 쉬운 것

- 허용 목록에 있어도 로그인이 필요하다. 브라우저 WebSocket은 `Authorization` 헤더를 붙일 수 없어서 `?token=`으로 확인한다.
- `OmokHandshakeInterceptor`는 이름만 오목이다. 토큰을 확인하고 `memberId`를 저장하는 일만 해서 그대로 함께 쓴다.
- 연결 시간 15분은 `teum.jwt.access-token-expiration` 값을 읽는다.

## 한계·다음 이슈

- 연결 목록이 서버 메모리에 있다. 서버를 늘리면 Redis 같은 공용 통로가 필요하다.
- 만료 직전의 토큰으로 다시 연결하면 비밀번호를 바꾼 뒤 약 30분까지 연결이 남을 수 있다.
- 운영 서버의 프록시가 이 주소의 WebSocket을 통과시키는지 배포한 뒤 확인해야 한다.
- 프런트에서 받는 일과 안 읽은 메시지 수는 다음 이슈에서 만든다.
