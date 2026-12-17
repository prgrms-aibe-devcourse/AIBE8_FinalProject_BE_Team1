# #175 오목 대전 매칭

- 이슈: #175 · 담당: 영서 · 작성일: 2026-12-16

## 한 줄 요약

WebSocket으로 `{"type":"MATCH"}`를 받으면 대기 목록에 넣고, 2명이 모이면 판을 만들어 두 사람에게 판 번호와 돌 색을 보낸다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 메시지 | 화면 → 서버 `{"type":"MATCH"}` / 서버 → 흑·백 `{"type":"MATCHED","gameId":"3f2a9c1e","stone":"BLACK"}` |
| 메시지 | 실패하면 보낸 사람에게만 `{"type":"ERROR","code":"OMOK_ALREADY_WAITING_EXCEPTION","message":"..."}` |
| 새 클래스 | `OmokMatchService` — 잠금 안에서 대기 목록에 넣고, 2명이면 판을 만든다 |
| 새 클래스 | `OmokMatchRepository` — 매칭 대기 줄 (`ArrayDeque<Long>`, 메모리) |
| 새 record | `OmokSocketRequest`(받는 편지), `OmokSocketResponse`(MATCHED 편지), `OmokSocketErrorResponse`(ERROR 편지) |
| 바뀐 것 | `OmokGame` — 흑·백 memberId 필드와 대전용 생성자. 혼자 두기용 `new OmokGame(id)`는 그대로 |
| 바뀐 것 | `OmokGameRepository` — 회원 번호 → 판 번호 Map (`saveGameIdByMember`, `findGameIdByMemberId`, `deleteMember`) |
| 바뀐 것 | `OmokWebSocketHandler` — 에코를 지우고 `type`으로 나누기, `BusinessException`을 ERROR 편지로 |
| 에러 | `OMOK_ALREADY_PLAYING_EXCEPTION`, `OMOK_ALREADY_WAITING_EXCEPTION` (둘 다 409) |

## 흐름

```
socket.send('{"type":"MATCH"}')
     → OmokWebSocketHandler.handleTextMessage()
          ① 연결 메모장에서 memberId 꺼내기
          ② JSON 글자 → OmokSocketRequest
          ③ type이 MATCH면 OmokMatchService.match(memberId)   ── 잠금 시작
               이미 대국 중 → OMOK_ALREADY_PLAYING_EXCEPTION
               이미 대기 중 → OMOK_ALREADY_WAITING_EXCEPTION
               대기 줄에 넣기
               1명이면 → 빈 값 (기다림, 아무 편지도 안 감)
               2명이면 → 앞에서 2명 꺼내기 (먼저 꺼낸 사람 = 흑)
                         판 만들기·저장, 두 회원 모두 "회원 → 판 번호" 적기
                         → 판을 돌려줌                       ── 잠금 끝
          ④ 판이 왔으면 흑에게 BLACK, 백에게 WHITE로 MATCHED
             (받을 사람의 연결은 OmokSessionRepository에서 찾는다)

예외(BusinessException) → catch → 보낸 사람에게만 ERROR 편지, 연결은 그대로
```

## 핵심 메서드

### `OmokMatchService.match(memberId)`

- 하는 일: 대국 중·대기 중인지 확인하고 줄에 넣는다. 2명이 되면 판을 만들어 돌려준다
- 왜: 7번이 기다리는데 12번과 20번이 동시에 누르면, 잠그지 않을 때 둘 다 7번을 꺼내 판이 2개 생긴다. `ConcurrentHashMap` 같은 안전한 자료구조는 **한 번의 동작**만 지켜 준다. "확인 → 넣기 → 2명 꺼내기"는 여러 동작이라 메서드 전체를 잠근다. 대기 목록이 하나라 잠금도 하나, 매칭은 순식간이라 한 줄로 세워도 느리지 않다

```java
@Synchronized
public Optional<OmokGame> match(Long memberId) {
    if (omokGameRepository.findGameIdByMemberId(memberId).isPresent()) { throw ... }
    if (omokMatchRepository.isWaiting(memberId)) { throw ... }
    omokMatchRepository.addWaiting(memberId);
```

### `OmokWebSocketHandler.handleTextMessage()`의 `catch`

- 하는 일: `BusinessException`을 잡아 ERROR 편지로 보낸다
- 왜: WebSocket 편지는 `DispatcherServlet`을 거치지 않아서 `GlobalExceptionHandler`가 돌지 않는다. 아무도 안 잡으면 스프링이 연결을 끊는다(1011). HTTP 실패 응답과 같은 `code`·`message`를 써서 화면이 똑같이 다루게 했다

```java
} catch (BusinessException e) {
    ErrorCode errorCode = e.getErrorCode();
    send(memberId, new OmokSocketErrorResponse("ERROR", errorCode.name(), errorCode.getMessage()));
}
```

## 헷갈리기 쉬운 것

- `@Synchronized`(롬복): `synchronized` 키워드와 같이 한 번에 한 스레드만 들어오게 한다. 다른 점은 `this` 대신 숨겨진 자물쇠 객체를 잠가서, 밖에서 같은 객체를 잠가도 엉키지 않는다
- 대기 목록은 그냥 `ArrayDeque`다. 잠금 안에서만 만지니까 안전하다. 반대로 회원 → 판 번호 Map은 `ConcurrentHashMap`이다. #176 돌 두기처럼 **매칭 잠금 밖**에서도 읽기 때문이다
- `handleTextMessage`의 `session`은 **보낸 사람** 것이다. 상대(먼저 기다린 사람)의 연결은 인자에 없어서 `OmokSessionRepository.findByMemberId`로 찾는다
- `"MATCH".equals(request.type())`: `type` 없이 `{}`가 와도 `null.equals`로 터지지 않게 글자를 앞에 둔다

## 한계·다음 이슈

- 판이 끝났을 때 `deleteMember`를 부르는 곳이 아직 없다. 지금은 한 번 매칭되면 서버를 끌 때까지 "대국 중"이다 → 승패·기권 처리(#176)에서 지운다
- ~~대기 중에 연결이 끊기면 줄에서 빠지지 않는다~~ → #193에서 해결
- JSON 모양이 틀린 편지(`{` 하나 등)는 `BusinessException`이 아니라서 아직 연결이 끊긴다
- 대기 목록이 메모리라 서버가 한 대일 때만 통한다
