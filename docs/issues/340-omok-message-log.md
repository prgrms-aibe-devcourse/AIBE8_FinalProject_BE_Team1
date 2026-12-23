# #340 오목 메시지 내용 로그를 debug로 내리기

- 이슈: #340 · 담당: Luvys99 · 작성일: 2026-12-23

## 한 줄 요약

오목 WebSocket으로 받은 메시지 내용이 운영 로그 파일에 쌓이지 않게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `OmokWebSocketHandler.handleTextMessage()` — 메시지 내용 로그를 `info`에서 `debug`로 내렸다 |

## 흐름

```
메시지 도착 → OmokWebSocketHandler.handleTextMessage()
     ① 보낸 회원 ID와 내용을 debug 로그로 남긴다 (기본 수준 info에서는 남지 않는다)
     ② type에 맞는 처리를 한다 (바뀐 것 없음)
```

- 왜: 회원이 보낸 값이 그대로 로그 파일에 쌓이고, 메시지를 많이 보내면 로그도 계속 늘어난다.
- 접속·종료 로그는 `info` 그대로라서 운영에서도 볼 수 있다.

## 다른 사람이 쓰는 법

- 로컬에서 메시지 내용을 보려면 이 설정으로 실행한다: `logging.level.grep.teum.domain.game.omok=debug`

## 한계·다음 이슈

- 접속 주소(`/ws?token=`)의 토큰이 nginx 접근 로그에 남는 문제는 이 이슈로 해결되지 않는다. 서버의 nginx 설정에서 막아야 한다.
