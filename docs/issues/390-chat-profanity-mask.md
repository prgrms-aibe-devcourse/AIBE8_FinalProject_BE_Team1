# #390 익명 전체 채팅 메시지의 욕설을 별표로 바꾸기

- 이슈: #390 · 담당: 현정 · 작성일: 2026-12-28

## 한 줄 요약

익명 전체 채팅에 보낸 메시지에 욕설이 있으면 그 글자만 별표로 바꿔 저장한다. (POL-CHAT-04)

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `ChatMessageService` — 저장하기 전에 `ProfanityChecker.maskProfanity()` 호출 |

## 흐름

```
POST /api/chat/messages → ChatController.createMessage()
     → ChatMessageService.createMessage()
          ① 오늘의 익명 이름을 가져온다
          ② 5초 동안 이미 5개를 보냈으면 429
          ③ 욕설을 가린 글자 수만큼 별표로 바꾼다
          ④ 바꾼 메시지를 저장한다
     → 저장한 메시지를 WebSocket으로 연결된 모두에게 보낸다
     → 201과 저장한 메시지를 돌려준다
```

## 핵심 메서드

### `ChatMessageService.createMessage()`

- 하는 일: 욕설을 별표로 바꾼 메시지를 저장하고 돌려준다.
- 왜: 저장하기 전에 바꾸면 응답과 조회와 실시간 전달에 모두 별표로 나온다.

```java
String maskedContent = profanityChecker.maskProfanity(request.getContent());
ChatMessage message = chatMessageRepository.save(new ChatMessage(memberId, nickname, maskedContent));
```

## 헷갈리기 쉬운 것

- 욕설 규칙은 자유게시판과 같은 `profanity-patterns.txt`를 쓴다. 게시판은 욕설이 있으면 등록을 거절하고 채팅은 별표로 바꿔 전송한다.
- 원래 메시지는 저장하지 않아서 별표로 바뀐 글자는 되돌릴 수 없다.

## 한계·다음 이슈

- 욕설을 놓치거나 평범한 말을 가리는 경우는 #395 이슈 정리에 있다.
- 이 기능을 배포하기 전에 저장된 메시지는 바꾸지 않는다. 7일이 지나면 지워진다. (#388)
- 1:1 채팅 메시지는 아직 별표로 바꾸지 않는다.
