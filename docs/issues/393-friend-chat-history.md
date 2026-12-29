# #393 친구와 1:1 채팅 메시지 보내기와 조회 API

- 이슈: #393 · 담당: 현정 · 작성일: 2026-12-28

## 한 줄 요약

로그인한 회원이 친구에게 1:1 메시지를 보내고 두 사람이 지난 대화를 50개씩 볼 수 있다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/chat/friends/{memberId}/messages` — 친구에게 메시지를 보낸다 |
| API | `GET /api/chat/friends/{memberId}/messages` — 최신 50개부터 준다 |
| 새 테이블 | `chat_room` — 두 회원의 대화방 |
| 새 테이블 | `chat_room_message` — 1:1 메시지 |
| 새 클래스 | `ChatRoomService` — 친구 확인과 대화방 만들기와 저장과 조회 |

## 흐름

```
POST /api/chat/friends/{memberId}/messages → ChatRoomController.createMessage()
     (로그인하지 않으면 401)
     (공백만 있거나 300자를 넘으면 400)
     → ChatRoomService.createMessage()
          ① 친구가 아니면 403
          ② 탈퇴한 친구면 404
          ③ 두 사람의 대화방을 찾는다. 없으면 만든다
          ④ 메시지를 저장한다
     → 201

GET /api/chat/friends/{memberId}/messages → ChatRoomController.getMessages()
     (로그인하지 않으면 401)
     → ChatRoomService.getMessages()
          ① 두 사람의 대화방을 찾는다. 없으면 빈 목록을 준다
          ② cursor보다 오래된 메시지를 51개 읽는다
          ③ 50개를 오래된 순으로 담고 두 사람의 지금 닉네임을 붙인다
          ④ 51번째가 있으면 hasNext가 true다
     → 200
```

## 핵심 메서드

### `ChatRoomRepository.createIfAbsent()`

- 하는 일: 두 사람의 대화방이 없으면 만들고 있으면 그대로 둔다.
- 왜: 작은 회원 번호를 항상 앞 칸에 넣어야 유니크 키가 한 쌍에 대화방 하나만 남긴다.

```sql
insert ignore into chat_room (low_member_id, high_member_id, created_at, updated_at)
values (least(:memberId, :otherMemberId), greatest(:memberId, :otherMemberId), :now, :now)
```

### `ChatRoomService.createMessage()`

- 하는 일: 받을 회원을 확인하고 대화방에 메시지를 저장한다.
- 왜: `READ_COMMITTED`여야 상대가 동시에 먼저 만든 대화방을 다시 조회할 때 찾는다.

```java
validateReceiver(memberId, friendId);
String nickname = memberService.getMember(memberId).getNickname();
ChatRoom chatRoom = getOrCreateChatRoom(memberId, friendId);
```

### `ChatRoomService.getMessages()`

- 하는 일: 로그인한 회원과 상대 회원의 대화방을 찾아 메시지를 읽는다.
- 왜: 로그인한 회원의 번호를 항상 넣어서 찾으므로 남의 대화방은 조회할 수 없다.

```java
Optional<ChatRoom> chatRoom = chatRoomRepository.findBetween(memberId, friendId);
if (chatRoom.isEmpty()) return CursorResponse.empty();
```

## 다른 사람이 쓰는 법

- 주소의 `memberId`에는 친구 목록 응답의 `memberId`를 넣는다.
- 응답의 `senderId`와 내 회원 번호를 비교해서 내가 보낸 메시지를 구분한다.
- 이전 메시지는 응답의 `nextCursor`를 `cursor`에 넣어 요청한다.
- 한 페이지 안에서는 오래된 메시지가 먼저 온다.

## 헷갈리기 쉬운 것

- 보내기는 친구인지 확인하고 조회는 확인하지 않는다. 친구를 끊어도 지난 대화는 볼 수 있기 때문이다.
- 닉네임은 `chat_room_message`에 저장하지 않는다. 회원이 닉네임을 바꾸면 지난 메시지에도 바뀐 닉네임을 보여 주기 때문이다.
- 탈퇴한 회원도 `friend`에 남아 있어서 친구인지 확인한 뒤 탈퇴했는지도 확인한다.
- 1:1 채팅에는 도배 제한이 없다. 익명 전체 채팅의 제한은 그대로다.

## 한계·다음 이슈

- 상대가 탈퇴하면 그 사람이 보낸 메시지의 `nickname`이 `null`이다. "탈퇴한 사용자"로 보여 주는 일은 상대 탈퇴 처리 이슈에서 만든다.
- 실시간 전달과 대화방 목록과 안 읽은 메시지 수와 나가기와 상대 탈퇴 처리와 금칙어 별표 처리와 신고는 다음 이슈에서 만든다.
- 친구를 끊었다가 다시 친구가 되면 지금은 같은 대화방을 쓴다. 새 대화방을 열려면 `chat_room`의 유니크 키를 바꿔야 한다.
