# #193 매칭 대기 중 연결이 끊기면 대기 목록에서 빼기

- 이슈: #193 · 담당: 영서 · 작성일: 2026-12-17

## 한 줄 요약

매칭을 기다리던 회원의 연결이 끊기면 대기 목록에서 뺀다. 같은 회원이 다른 탭으로 다시 접속해 있으면 빼지 않는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 고친 버그 | 대기 중에 탭을 닫아도 줄에 남아서, 다음 사람이 없는 회원과 매칭되고 혼자 기다렸다. 둘 다 "대국 중"으로 남아 다시 매칭도 못 했다 (#175) |
| 새 메서드 | `OmokMatchRepository.removeWaiting(memberId)` — 줄에서 빼기 |
| 새 메서드 | `OmokMatchService.cancel(memberId)` — `@Synchronized`, `match()`와 같은 잠금 |
| 바뀐 것 | `OmokWebSocketHandler.afterConnectionClosed()` — 이 회원의 연결이 하나도 안 남았을 때만 `cancel` |

## 흐름

```
탭 닫기·새로고침·와이파이 끊김
     → OmokWebSocketHandler.afterConnectionClosed()
          ① omokSessionRepository.deleteByMemberId(memberId, session)
             (이 연결이 아직 목록에 있을 때만 빠진다, #174)
          ② 이 회원의 연결이 남아 있나?
             남아 있음(다른 탭) → 아무것도 안 함
             없음             → omokMatchService.cancel(memberId) → 줄에서 빼기
                                (줄에 없던 회원이면 아무 일도 안 일어남)
```

## 핵심 메서드

### `afterConnectionClosed()`의 "연결이 하나도 안 남았을 때만"

- 하는 일: 진짜로 나간 회원만 줄에서 뺀다
- 왜: 7번이 탭 A로 접속 → 탭 B로 다시 접속해 `MATCH` → 탭 A가 늦게 끊기는 경우가 있다. 끊길 때마다 바로 빼면 **살아 있는 탭 B의 대기까지 빠진다.** ①에서 탭 A는 목록에서 빠지지 않으므로(탭 B가 자리에 있음) ②에서 연결이 남아 있다고 보고 넘어간다

```java
omokSessionRepository.deleteByMemberId(memberId, session);
if (omokSessionRepository.findByMemberId(memberId).isEmpty()) {
    omokMatchService.cancel(memberId);
}
```

### `OmokMatchService.cancel()`

- 하는 일: 줄에서 뺀다
- 왜: 대기 줄(`ArrayDeque`)은 잠금 안에서만 만지기로 했다. 7번이 끊기는 순간 12번이 `MATCH`를 누르면 "빼기"와 "꺼내기"가 동시에 일어난다. `match()`와 같은 `@Synchronized` 잠금(롬복이 만든 `$lock` 하나)을 써서 둘이 한 줄로 선다

## 헷갈리기 쉬운 것

- `synchronized (X)`는 X에 대한 접근을 막지 않는다. **같은 X로 잠근 코드끼리만** 동시에 못 들어간다. 그래서 대기 줄을 만지는 `match`와 `cancel`이 둘 다 같은 잠금을 써야 한다
- `Queue.remove(Object)`는 지울 게 없으면 `false`만 돌려준다. 줄에 없던 회원이 끊겨도 에러가 나지 않는다

## 한계·다음 이슈

- 대국 중에 끊기는 경우(30초 기다리기)는 #178
- 판이 끝났을 때 "대국 중" 기록 지우기는 #176
