# #418 친구와 1:1 채팅 메시지의 욕설을 별표로 바꾸기

- 이슈: #418 · 담당: 현정 · 작성일: 2026-12-30

## 한 줄 요약

친구에게 보낸 1:1 메시지에 욕설이 있으면 그 글자만 별표로 바꿔 저장한다. (POL-CHAT-04)

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `ChatRoomService` — 저장하기 전에 `ProfanityChecker.maskProfanity()` 호출 |

## 흐름

```
POST /api/chat/friends/{memberId}/messages → ChatRoomController.createMessage()
     → ChatRoomService.createMessage()
          ① 친구가 아니면 403, 탈퇴한 상대면 404
          ② 두 사람의 대화방을 찾고 없으면 만든다
          ③ 욕설을 가린 글자 수만큼 별표로 바꾼다
          ④ 바꾼 메시지를 저장한다
     → 저장한 메시지를 두 사람의 WebSocket 연결에 보낸다
     → 201과 저장한 메시지를 돌려준다
```

## 핵심 메서드

### `ChatRoomService.createMessage()`

- 하는 일: 욕설을 별표로 바꾼 메시지를 저장하고 돌려준다.
- 왜: 저장하기 전에 바꾸면 응답과 조회와 실시간 전달에 모두 별표로 나온다.

```java
String maskedContent = profanityChecker.maskProfanity(request.getContent());
ChatRoomMessage message =
        chatRoomMessageRepository.save(new ChatRoomMessage(chatRoom, memberId, maskedContent));
```

## 헷갈리기 쉬운 것

- 익명 전체 채팅은 `ChatMessageService`가 저장하고 1:1 채팅은 `ChatRoomService`가 저장한다. 그래서 별표 처리를 각각 호출한다.
- 원래 메시지는 저장하지 않아서 별표로 바뀐 글자는 되돌릴 수 없다.

## 한계·다음 이슈

- 욕설을 놓치거나 평범한 말을 가리는 경우는 #395 이슈 정리에 있다.
- 이 기능을 배포하기 전에 저장된 메시지는 바꾸지 않는다. 1:1 채팅에는 7일 삭제가 없어서 그대로 남는다.
