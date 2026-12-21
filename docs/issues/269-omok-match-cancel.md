# #269 오목 매칭 취소

- 이슈: #269 · 담당: 영서 · 작성일: 2026-12-21

## 한 줄 요약

대기 중에 `{"type":"CANCEL"}`을 보내면 대기 줄에서 빠진다. 전에는 연결이 끊길 때만 빠졌다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 메시지 | 화면 → 서버 `{"type":"CANCEL"}`. 답장은 없다 |
| 바뀐 것 | `OmokWebSocketHandler` — `CANCEL` 분기에서 이미 있던 `OmokMatchService.cancel()`을 부른다 |

## 흐름

```
socket.send('{"type":"CANCEL"}')
     → OmokWebSocketHandler.handleTextMessage()   type이 CANCEL
     → OmokMatchService.cancel(memberId)          @Synchronized: 매칭과 한 번에 하나씩
          대기 줄에 있으면 뺀다 / 없으면 아무 일도 하지 않는다
```

## 핵심 메서드

### `OmokMatchService.cancel()`

- 하는 일: 대기 줄에서 회원을 뺀다. #193(연결이 끊기면 대기에서 빼기)에서 만든 메서드를 메시지로도 부른다
- 왜 답장을 보내지 않나: 화면은 [취소]를 누르는 순간 처음 화면으로 돌아간다. 취소가 닿기 직전에 이미 매칭됐으면 서버는 그 판을 대국 중으로 보고, 화면은 이어서 오는 `MATCHED`로 그 판을 보여 준다
- 왜 잠그나: `match()`와 같은 잠금(`@Synchronized`)이라, "꺼내서 판 만들기"와 "빼기"가 섞이지 않는다

```java
else if ("CANCEL".equals(request.type())) {
    omokMatchService.cancel(memberId);
}
```

## 한계·다음 이슈

- 화면(취소 버튼, 매칭 중 표시)은 FE #183
