# #373 오목 친구 대국

- 이슈: #373 · 담당: Luvys99 · 작성일: 2026-12-24

## 한 줄 요약

친구를 오목 대국에 초대하고, 30초 안에 수락하면 바로 둔다. 점수에는 넣지 않고 상대 전적만 남긴다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 소켓 요청 | `INVITE`·`INVITE_ACCEPT`·`INVITE_REJECT`(`friendId`), `INVITE_CANCEL` |
| 새 소켓 응답 | `INVITE_SENT`·`INVITED`(`friendId`, `friendNickname`, `expiresAt`), `INVITE_CLOSED`(`friendId`, `reason`) |
| 바뀐 소켓 응답 | `MATCHED`·`RESUMED`에 `friendId`. 친구 대국이면 상대의 회원 번호, 아니면 null |
| 새 API | `GET /api/games/records/friends` — 친구 대국을 둔 상대마다 승·패·무 |
| 새 칸 | `omok_record.friend_game` — 기존 판은 모두 0(랜덤 매칭) |
| 연결 | 회원당 하나. 새로 접속하면 앞 연결을 4001 `REPLACED`로 끊는다. 30초마다 ping을 보낸다 |

## 흐름

```
INVITE → 내가 대국·대기·초대 중이 아닌지 → 친구인지 → 친구가 대국 중이 아닌지 → 접속 중인지
  → 두 사람에게 INVITE_SENT / INVITED
INVITE_ACCEPT → 초대가 남아 있는지 → 아직 친구인지 → 흑·백을 랜덤으로 정해 판 만들기
  → 두 사람에게 MATCHED (그 뒤는 랜덤 매칭과 같다)
```

- 서로 초대하면 수락한 것으로 보고 바로 판을 만든다
- 거절되면 보낸 사람에게만 `ERROR`가 간다: `NOT_FRIEND`, `OMOK_FRIEND_PLAYING`, `OMOK_FRIEND_OFFLINE`, `OMOK_ALREADY_INVITED`, `OMOK_INVITE_NOT_FOUND` (모두 뒤에 `_EXCEPTION`)
- 초대가 판이 되지 못하면 두 사람에게 이유가 간다: `REJECTED`, `CANCELED`, `EXPIRED`, `PLAYING`(다른 대국을 시작), `DISCONNECTED`

## 핵심 메서드

### `OmokMatchService.startGame()`

- 하는 일: 랜덤 매칭·AI 대전·친구 대국의 판을 모두 여기서 만들고, 두 사람을 대기 줄과 다른 초대에서 뺀다
- 왜: 초대·수락·매칭이 같은 잠금 안에서 움직이고 판을 만드는 곳이 하나라, 한 사람이 두 판에 들어갈 수 없다

### `OmokWebSocketHandler.afterConnectionEstablished()`

- 하는 일: 앞 연결을 끊고, 남은 초대와 두던 판을 새 연결에 다시 보낸다
- 왜: 전에는 앞 연결이 열린 채로 아무것도 받지 못해 화면이 이유 없이 멈췄다

### `GameRecordService.save()`

- 하는 일: 친구 대국이면 판만 남기고 점수·전적은 건너뛴다
- 왜: 친구끼리 일부러 져 주면 랭킹을 올릴 수 있다

## 다른 사람이 쓰는 법

- 화면은 닫힘 번호가 4001이면 다시 연결하지 않아야 한다. 다시 연결하면 두 창이 번갈아 서로를 끊는다
- 상대 전적에는 지금은 친구가 아닌 회원도 들어 있다. 친구 목록의 회원 번호와 맞춰 쓴다

## 헷갈리기 쉬운 것

- 랜덤 매칭에서 우연히 친구를 만난 판은 점수에만 들어가고 상대 전적에는 없다
- ping은 브라우저가 알아서 답한다. 화면 코드에는 보이지 않는다
- 창을 바꾸는 동안에도 한 수 30초는 계속 흐른다

## 한계·다음 이슈

- 초대는 메모리에만 있어서 서버를 다시 켜면 사라진다. 서버를 2대로 늘리면 매칭처럼 함께 바꿔야 한다
- 로그인하자마자 접속하는 것과 초대 화면은 프론트 이슈에서 만든다. 그 전에는 오목 화면을 연 친구만 초대할 수 있다
