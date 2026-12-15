# #174 오목 대전 WebSocket 연결·인증

- 이슈: #174 · 담당: 영서 · 작성일: 2026-12-15

## 한 줄 요약

오목 실시간 대전용 WebSocket 입구 `/ws`를 열고, 접속할 때 JWT를 확인해 회원별 연결 목록에 넣는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 주소 | `ws://<서버>/ws?token=<Access 토큰>` — 오목 대전 접속. 지금은 받은 글자를 그대로 돌려준다(에코) |
| 새 클래스 | `OmokHandshakeInterceptor` (`global/security`) — 접속 직전에 토큰을 확인하는 문지기 |
| 새 클래스 | `OmokWebSocketHandler` (`omok/controller`) — 접속·메시지·끊김을 받는 입구 |
| 새 클래스 | `OmokSessionRepository` — memberId → 연결(`WebSocketSession`) 목록, 메모리 |
| 새 클래스 | `WebSocketConfig` (`global/config`) — `/ws`에 문지기와 핸들러를 연결, 프론트 주소만 받음 |
| 바뀐 것 | `SecurityConfig` — `/ws`를 `permitAll` (인증은 문지기가 한다) |
| 바뀐 것 | `build.gradle` — `spring-boot-starter-websocket` |

STOMP 대신 **순수 WebSocket**을 썼다. 오목은 메시지 종류가 적고(매칭·두기·기권) 서버가 한 대라, 연결 목록을 직접 들고 골라 보내는 것으로 충분하다.

## 흐름

```
new WebSocket("ws://localhost:8080/ws?token=<Access 토큰>")
     → SecurityConfig: /ws는 통과
     → OmokHandshakeInterceptor.beforeHandshake()
          ① 주소에서 ?token= 꺼내기
          ② jwtProvider.parseAccessToken(token)
             없음·모양 틀림·다른 키·만료 → 401, 접속 거절 (핸들러까지 안 감)
          ③ 연결 메모장(attributes)에 memberId 적기
     → WebSocket 연결됨
     → OmokWebSocketHandler.afterConnectionEstablished()
          메모장의 memberId로 OmokSessionRepository.save(memberId, session)

메시지 → handleTextMessage() → 같은 글자를 돌려줌 (매칭·돌 두기는 #175·#176)

끊김 → afterConnectionClosed()
          OmokSessionRepository.deleteByMemberId(memberId, session)
```

## 핵심 메서드

### `OmokHandshakeInterceptor.beforeHandshake()`

- 하는 일: WebSocket으로 바뀌기 전에 토큰을 확인한다. `true`면 들여보내고, `false`면 401로 거절한다
- 왜: 브라우저의 `new WebSocket()`은 `Authorization` 헤더를 붙일 수 없어 `JwtAuthenticationFilter`가 토큰을 못 본다. 그래서 토큰을 주소에 붙이고 여기서 직접 확인한다. Access 토큰은 15분이면 끝나서 주소가 서버 로그에 남아도 피해가 짧다

```java
LoginMember loginMember = jwtProvider.parseAccessToken(token);
attributes.put("memberId", loginMember.memberId());
return true;
```

### `OmokSessionRepository.deleteByMemberId(memberId, session)`

- 하는 일: 끊긴 연결을 목록에서 뺀다
- 왜: 같은 회원이 탭 B로 다시 접속하면 탭 A 자리를 덮어쓴다. 그 뒤 탭 A가 끊길 때 memberId만 보고 빼면 **살아 있는 탭 B가 지워진다.** 그래서 "이 연결이 아직 그 자리에 있을 때만" 뺀다

```java
sessions.remove(memberId, session);
```

## 헷갈리기 쉬운 것

- 핸들러는 **하나만** 만들어져 모든 접속이 같이 쓴다. 지금 보낸 사람의 연결은 필드가 아니라 메서드 인자 `session`이다
- `attributes`(연결 메모장): 연결마다 하나씩 붙는 Map. 문지기가 적은 값을 핸들러에서 `session.getAttributes().get("memberId")`로 꺼낸다
- 토큰은 **접속할 때 한 번만** 본다. 대국 중에 Access 토큰이 만료돼도 이미 연결된 것은 끊기지 않는다
- `ConcurrentHashMap`은 `put`·`get`·`remove` 한 번씩은 동시에 불려도 안전하다. "확인하고 꺼내기"처럼 두 동작을 이으면 따로 잠가야 한다 (매칭 #175)
- `setAllowedOrigins`: 브라우저는 접속할 때 출발 주소(Origin)를 보낸다. 기본값은 같은 주소만 받아서, `readme.cors.allowed-origins`(프론트 주소)를 같이 쓴다

## 한계·다음 이슈

- 연결 목록이 메모리에 있어서 서버가 한 대일 때만 통한다. 여러 대가 되면 서버끼리 소식을 전할 장치(Redis 등)가 필요하다
- 메시지는 아직 에코만 한다. 매칭 #175, 돌 두기 #176, 시간 제한 #177, 연결 끊김 30초 #178
