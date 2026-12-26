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

## 흐름

```
GET /api/chat/nicknames/me → ChatController.getMyNickname()
     (로그인하지 않으면 401)
     → ChatNicknameService.getTodayNickname()
          ① 한국 시간으로 오늘 날짜를 구한다
          ② getNicknameForUpdate()로 오늘 이름을 찾는다. 없으면 만든다
     → 200
```

## 핵심 메서드

### `ChatNicknameService.getTodayNickname()`

- 하는 일: 오늘 이름을 돌려준다. 메시지를 보낼 때와 같은 메서드로 이름을 정한다.
- 왜: 같은 메서드를 써서 조회한 이름과 보낸 메시지의 이름이 같다.
- 왜: `READ_COMMITTED`여야 동시에 온 다른 조회가 먼저 만든 이름을 읽는다.

```java
@Transactional(isolation = Isolation.READ_COMMITTED)
public ChatNicknameResponse getTodayNickname(Long memberId) {
    String nickname = getNicknameForUpdate(memberId, LocalDate.now(KOREA_ZONE));
```

## 다른 사람이 쓰는 법

- 이름은 한국 시간 0시마다 바뀐다. 0시가 지나면 다시 조회한다.
- 메시지 보내기 응답의 `nickname`도 그때의 이름이다.

## 헷갈리기 쉬운 것

- 조회 API지만 오늘 이름이 없으면 `chat_nickname`에 한 줄을 저장한다.
- `READ_COMMITTED`를 빼면 이름이 없는 회원의 동시 조회가 실패한다. MySQL 기본 격리 수준은 처음 읽은 결과를 계속 보여 주기 때문이다.

## 한계·다음 이슈

- 메시지를 보내지 않고 조회만 한 회원도 하루 이름 조합 2,500개 가운데 하나를 쓴다.
