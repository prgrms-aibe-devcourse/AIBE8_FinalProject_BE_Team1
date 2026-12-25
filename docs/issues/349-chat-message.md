# #349 익명 전체 채팅 메시지 보내기와 조회 API

- 이슈: #349 · 담당: 현정 · 작성일: 2026-12-24

## 한 줄 요약

로그인한 회원이 익명으로 메시지를 보내고 비로그인도 메시지를 50개씩 볼 수 있다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/chat/messages` — 메시지를 저장한다 |
| API | `GET /api/public/chat/messages` — 최신 50개부터 준다 |
| 새 테이블 | `chat_message` — 메시지와 보낼 때의 익명 이름 |
| 새 테이블 | `chat_nickname` — 회원의 날짜별 익명 이름 |
| 새 클래스 | `ChatMessageService` — 저장과 조회와 도배 제한 |
| 새 클래스 | `ChatNicknameService` — 오늘의 익명 이름을 준다 |
| 바뀐 것 | `ErrorCode` — `CHAT_MESSAGE_TOO_FREQUENT_EXCEPTION` 추가 |

## 흐름

```
POST /api/chat/messages → ChatController.createMessage()
     (로그인하지 않으면 401)
     (공백만 있거나 300자를 넘으면 400)
     → ChatMessageService.createMessage()
          ① 오늘의 익명 이름을 가져온다. 없으면 만든다
          ② 5초 안에 보낸 메시지가 5개면 429
          ③ 메시지와 익명 이름을 저장한다
     → 201

GET /api/public/chat/messages → ChatController.getMessages()
     → ChatMessageService.getMessages()
          ① cursor보다 오래된 메시지를 51개 읽는다
          ② 50개를 오래된 순으로 담는다
          ③ 51번째가 있으면 hasNext가 true다
     → 200
```

## 핵심 메서드

### `ChatNicknameService.getNicknameForUpdate()`

- 하는 일: 오늘의 익명 이름을 만들거나 찾고 그 행을 잠근다.
- 왜: 유니크 제약이 같은 날 같은 이름을 막는다.
- 왜: 행을 잠가야 동시에 보낸 메시지를 한 건씩 센다.

```java
createIfAbsent(memberId, date);
return chatNicknameRepository
        .findByMemberIdAndNicknameDateForUpdate(memberId, date)
```

### `ChatMessageService.createMessage()`

- 하는 일: 도배를 검사하고 메시지를 저장한다.
- 왜: `READ_COMMITTED`여야 잠금을 기다리는 동안 저장된 메시지도 센다.

```java
String nickname = chatNicknameService.getNicknameForUpdate(memberId, LocalDate.now(KOREA_ZONE));
validateSendRate(memberId);
```

## 다른 사람이 쓰는 법

- 이전 메시지는 응답의 `nextCursor`를 `cursor`에 넣어 요청한다.
- 한 페이지 안에서는 오래된 메시지가 먼저 온다.
- 429를 받으면 응답의 `message`를 화면에 보여 준다.

## 헷갈리기 쉬운 것

- `READ_COMMITTED`: 조회할 때마다 그때까지 커밋된 데이터를 읽는 격리 수준이다.
- `REQUIRES_NEW`: 부른 쪽과 다른 트랜잭션을 새로 열어 따로 커밋한다.

## 한계·다음 이슈

- 새 메시지 실시간 전달과 금칙어 별표 처리와 7일 지난 메시지 삭제는 다음 이슈에서 만든다.
- 익명 이름 조합은 2,500개다. 하루에 쓰는 회원이 그 수에 가까워지면 단어를 늘린다.
- 여러 문자를 합친 이모지(가족 이모지 등)는 1자보다 많게 센다.
