# #154 오목 새 판 만들기·판 보기 API

- 이슈: #154 · 담당: 영서 · 작성일: 2026-12-14

## 한 줄 요약

오목 새 판을 만들고, 판 번호로 판 전체를 다시 받는 API를 만들었다. 판은 DB가 아니라 서버 메모리에 둔다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/public/omok/games` — 흑 차례인 빈 판을 만든다 (201) |
| API | `GET /api/public/omok/games/{gameId}` — 판 전체를 준다. 없는 판은 404 |
| 새 클래스 | `OmokGameRepository` — 진행 중인 판을 메모리(`ConcurrentHashMap`)에 보관 |
| 새 클래스 | `OmokService` — 판 번호를 만들고, 판을 찾아 응답으로 바꾼다 |
| 새 클래스 | `OmokMapper` — `OmokGame` → `OmokGameResponse` |
| 새 클래스 | `OmokController`, `OmokControllerDocs` |
| 바뀐 것 | `ErrorCode` — `OMOK_GAME_NOT_FOUND_EXCEPTION` 추가 |

## 흐름

```
POST /api/public/omok/games → OmokController.createGame()
     → OmokService.createGame()
          ① 무작위 8글자 판 번호로 new OmokGame(id)
          ② omokGameRepository.save(game)
     → 201 판 전체

GET /api/public/omok/games/{gameId} → OmokController.getGame()
     → OmokService.getGame()
          ① omokGameRepository.findById(gameId)
             없으면 → OMOK_GAME_NOT_FOUND_EXCEPTION (404)
     → 200 판 전체
```

## 핵심 메서드

### `OmokGameRepository`

- 하는 일: 판 번호 → 판을 `Map`에 넣고 꺼낸다
- 왜: 오목 한 판은 길어야 몇십 분이고 한 수마다 판이 바뀌어서, 한 수마다 DB에 쓰면 부하만 생긴다. 서버를 끄면 판이 사라지는 대신 빠르다. 전적은 끝난 판의 결과만 DB에 저장한다 (다음 작업). 보관 장소가 DB가 아니어도 "꺼내고 넣기"는 Repository가 맡는다

```java
private final Map<String, OmokGame> games = new ConcurrentHashMap<>();
```

### `OmokService.createGame()`

- 하는 일: 판 번호를 붙여 새 판을 만들고 보관한다
- 왜: 판 번호를 1, 2, 3 순서로 붙이면 남의 판 번호를 쉽게 짐작할 수 있어서 무작위 글자를 쓴다. 진짜 방어(이 사람이 판의 참가자인가)는 실시간 대전에서 한다

```java
OmokGame game = new OmokGame(UUID.randomUUID().toString().substring(0, 8));
omokGameRepository.save(game);
```

### `OmokGameResponse`

- 하는 일: 판 전체(`board`·`turn`·`status`·`lastMove`·`moves`·`winLine`·`resigned`)를 담는다
- 왜: 바뀐 것만 보내면 새로고침했을 때 지난 수를 그릴 수 없고, 실시간 대전에서 메시지 하나를 놓치면 화면이 서버와 어긋난다. 판 전체를 보내면 다음 응답으로 저절로 맞춰진다. 15×15라 몇 KB다

## 헷갈리기 쉬운 것

- 규칙 검사는 서비스에 없다. 서비스는 판을 찾아 넘기기만 하고, 규칙은 `OmokGame`·`OmokBoard`가 스스로 한다 (#153)
- `@Repository`인데 JPA가 아니다. 스프링 빈으로 하나만 만들어져서 모든 요청이 같은 `Map`을 본다

## 한계·다음 이슈

- 서버를 다시 켜면 진행 중인 판이 사라진다. 판이 끝나도 지우지 않아서 계속 쌓인다 (오래된 판 정리는 실시간 대전 때)
- 서버가 여러 대가 되면 판이 서버마다 따로 있다. 그때는 Redis로 옮긴다 (Repository만 바꾸면 된다)
- 돌 두기: #155, 무르기·기권: #156
