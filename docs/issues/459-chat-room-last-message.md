# #459 대화방 목록에 마지막 메시지와 시각 넣기

- 이슈: #459 · 담당: 현정 · 작성일: 2026-12-31

## 한 줄 요약

1:1 대화방 목록 응답에 방마다 마지막 메시지를 넣는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 API | `GET /api/chat/rooms` — 응답에 `lastMessage` 추가 |
| 바뀐 것 | `ChatRoomResponse`, `ChatRoomMessageRepository`, `ChatRoomService` |

## 흐름

```
GET /api/chat/rooms → ChatRoomService.getRooms()
     ① 내 대화방과 안 읽은 메시지 수를 읽는다
     ② 나와 상대의 닉네임을 한 번에 읽는다
     ③ 방마다 마지막 메시지를 한 번에 읽는다
     → 200 [{ roomId, memberId, nickname, unreadCount, active, lastMessage }]
```

## 핵심 메서드

### `ChatRoomMessageRepository.findLastMessages()`

- 하는 일: 대화방 번호 목록을 받아서 방마다 번호가 가장 큰 메시지를 읽는다.
- 왜: 방마다 따로 조회하면 방이 늘어난 만큼 쿼리도 늘어난다. 그래서 한 번에 읽는다.

## 다른 사람이 쓰는 법

- `lastMessage`는 1:1 메시지 조회 응답과 모양이 같다.
- 가려진 메시지면 `hidden`이 `true`이고 `content`에 안내 문구가 온다.

## 헷갈리기 쉬운 것

- 나간 뒤 새 메시지가 없는 방은 목록에 나오지 않는다. 그래서 나가기 전의 메시지는 오지 않는다.
- 욕설은 저장할 때 별표로 바뀌므로 여기서 다시 바꾸지 않는다.
