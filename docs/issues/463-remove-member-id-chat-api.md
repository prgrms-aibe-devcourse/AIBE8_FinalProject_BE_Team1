# #463 안 쓰는 회원 번호 1:1 채팅 API 지우기

- 이슈: #463 · 담당: 현정 · 작성일: 2026-12-31

## 한 줄 요약

대화방 번호 API로 바뀐 뒤 쓰지 않는 1:1 채팅 API 세 개를 지운다.

## 한 일

| 지운 API | 대신 쓰는 API |
| --- | --- |
| `GET /api/chat/friends/{memberId}/messages` | `GET /api/chat/rooms/{roomId}/messages` |
| `PUT /api/chat/friends/{memberId}/read` | `PUT /api/chat/rooms/{roomId}/read` |
| `DELETE /api/chat/friends/{memberId}/room` | `DELETE /api/chat/rooms/{roomId}` |

세 API만 쓰던 `findLatestIdBetween()`도 지웠다.

## 헷갈리기 쉬운 것

- `POST /api/chat/friends/{memberId}/messages`는 남긴다. 아직 대화방이 없는 친구에게 처음 보낼 때 필요하다.
- 예전 API는 대화방이 없어도 빈 목록이나 204를 줬다. 대화방 번호 API는 404를 준다.
- 예전 API로 확인하던 테스트는 대화방 번호 API로 옮겼다.
