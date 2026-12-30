# #419 1:1 대화방 목록과 안 읽은 메시지 수 API

- 이슈: #419 · 담당: 현정 · 작성일: 2026-12-30

## 한 줄 요약

내 1:1 대화방 목록과 방마다 안 읽은 메시지 수를 조회하고, 어디까지 읽었는지 저장한다. (POL-CHAT-22, 23, 25)

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 API | `GET /api/chat/rooms` — 대화방 목록과 안 읽은 메시지 수 |
| 새 API | `PUT /api/chat/friends/{memberId}/read` — 읽음 처리 |
| 새 파일 | `V20261230_1040__add_chat_room_last_read.sql` — `chat_room`에 회원마다 마지막으로 읽은 메시지 번호 칸과 인덱스 추가 |
| 새 클래스 | `ChatRoomResponse`, `ChatReadRequest`, `ChatRoomUnreadCount` |
| 바뀐 것 | `ChatRoom`, `ChatRoomRepository`, `ChatRoomMessageRepository`, `ChatRoomService`, `ChatRoomController` |

## 흐름

```
GET /api/chat/rooms → ChatRoomController.getRooms()
     → ChatRoomService.getRooms()
          ① 내 대화방과 방마다 안 읽은 메시지 수를 최근 대화 순서로 읽는다
          ② 상대 닉네임을 한 번에 읽어 붙인다 (탈퇴한 상대는 null)
     → 200 [{ memberId, nickname, unreadCount }]

PUT /api/chat/friends/{memberId}/read { "messageId": 345 } → ChatRoomController.markAsRead()
     → messageId가 없으면 400
     → ChatRoomService.markAsRead()
          ① 두 사람의 대화방을 찾는다. 없으면 아무것도 하지 않는다
          ② 그 방에서 messageId보다 크지 않은 마지막 메시지 번호를 찾는다
          ③ 전에 읽은 번호보다 크면 저장한다
     → 204
```

## 핵심 메서드

### `ChatRoomRepository.findUnreadCounts()`

- 하는 일: 내 대화방의 상대 회원 번호와 안 읽은 메시지 수를 읽는다.
- 왜: 상대가 보냈고 내가 읽은 번호보다 큰 메시지만 센다. 친구인지는 보지 않아서 친구를 끊은 상대의 방도 나온다.

### `ChatRoomService.markAsRead()`

- 하는 일: 화면에서 본 마지막 메시지까지 읽은 것으로 저장한다.
- 왜: "지금까지 모두"로 처리하면 그 순간에 온 새 메시지도 읽은 것이 된다. 그래서 메시지 번호를 받는다.

```java
.findLastIdUpTo(room.getId(), messageId)
.ifPresent(lastId -> chatRoomRepository.updateLastRead(room.getId(), memberId, lastId))
```

## 다른 사람이 쓰는 법

- 프런트는 대화를 열거나 보고 있는 대화에 새 메시지가 오면 마지막 메시지 번호로 읽음 처리를 부른다.
- 친구 목록에 없는 상대의 방이면 친구를 끊었거나 탈퇴한 상대다.

## 헷갈리기 쉬운 것

- `low_last_read_message_id`는 두 회원 중 번호가 작은 회원의 칸이고 `high_last_read_message_id`는 큰 회원의 칸이다.
- `greatest`(둘 중 큰 값을 고르는 SQL 함수)로 저장해서 요청 순서가 바뀌어도 읽은 위치가 뒤로 돌아가지 않는다.
- 이 기능을 배포하기 전에 저장된 메시지는 모두 읽은 것으로 시작한다.

## 한계·다음 이슈

- 대화방 목록은 나누지 않고 한 번에 준다.
- 한 창에서 읽어도 다른 창에 바로 알리지 않는다. 목록을 다시 조회해야 바뀐다.
- 탈퇴한 상대를 "탈퇴한 사용자"로 보여 주는 일은 상대 탈퇴 처리 이슈에서 한다.
- 채팅방 나가기는 #420에서 만든다.
