# #386 내 오늘 익명 이름 조회 API

- 이슈: #386 · 담당: 현정 · 작성일: 2026-12-26

## 한 줄 요약

로그인한 회원이 메시지를 보내기 전에도 오늘 쓸 익명 이름을 조회한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/chat/nicknames/me` — 내 오늘 익명 이름 |
| 새 DTO | `ChatNicknameResponse` — `nickname`만 담는다 |
| 바뀐 것 | `ChatNicknameService` — `getTodayNickname()` 추가 |
| 바뀐 것 | `ChatNicknameRepository` — 잠그지 않고 읽는 메서드 추가 |

## 흐름

```
GET /api/chat/nicknames/me → ChatController.getMyNickname()
     (로그인하지 않으면 401)
     → ChatNicknameService.getTodayNickname()
          ① 한국 시간으로 오늘 날짜를 구한다
          ② createIfAbsent()로 오늘 이름이 없으면 만든다
          ③ 저장된 이름을 잠그지 않고 읽는다
     → 200
```

## 핵심 메서드

### `ChatNicknameService.getTodayNickname()`

- 하는 일: 오늘 이름을 돌려준다. 메시지를 보낼 때와 같은 `createIfAbsent()`로 이름을 만든다.
- 왜: 같은 메서드로 만들어서 조회한 이름과 보낸 메시지의 이름이 같다.
- 왜: 트랜잭션으로 묶지 않아야 조회 한 건이 DB 연결을 한 번에 하나만 쓴다.

```java
LocalDate today = LocalDate.now(KOREA_ZONE);
createIfAbsent(memberId, today);
ChatNickname chatNickname = chatNicknameRepository
        .findByMemberIdAndNicknameDate(memberId, today)
```

## 다른 사람이 쓰는 법

- 이름은 한국 시간 0시마다 바뀐다. 0시가 지나면 다시 조회한다.
- 메시지 보내기 응답의 `nickname`도 그때의 이름이다.

## 헷갈리기 쉬운 것

- 조회 API지만 오늘 이름이 없으면 `chat_nickname`에 한 줄을 저장한다.
- `getTodayNickname()`에 `@Transactional`을 붙이지 않는다. 붙이면 이름을 만드는 `REQUIRES_NEW`가 연결을 하나 더 잡는다. 동시에 온 첫 조회들이 연결 10개를 모두 잡고 서로 기다리다 30초 뒤에 실패한다.

## 한계·다음 이슈

- 이름이 없는 회원의 첫 메시지 보내기는 아직 연결을 두 개 쓴다. Codex 탭을 열 때 이름을 먼저 조회해서 이런 경우는 드물다.
- 메시지를 보내지 않고 조회만 한 회원도 하루 이름 조합 2,500개 가운데 하나를 쓴다.
