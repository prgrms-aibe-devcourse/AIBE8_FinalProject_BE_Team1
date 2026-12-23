# #307 혼자 하는 미니게임 내 최고 기록 (HTTP 상태 코드·포트 번호·지뢰찾기)

- 이슈: #307 · 담당: 영서 · 작성일: 2026-12-23

## 한 줄 요약

HTTP 상태 코드·포트 번호 퀴즈와 지뢰찾기(난이도별)의 끝낸 판을 받아, 회원·게임마다 끝낸 판 수와 최고 기록 한 줄을 남긴다. 랭킹은 없다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/games/arcade/records/me` — 모든 게임의 내 기록. 끝낸 판이 없는 게임은 빈 기록 |
| API | `POST /api/games/arcade/records` — 끝낸 판 하나(게임·점수·걸린 시간)를 남기고, 최고 기록보다 좋으면 바꾼다 |
| 새 테이블 | `arcade_record` — 회원·게임마다 한 줄 (`uk_arcade_record_member_game`) |
| 새 enum | `ArcadeGame` — 게임 5개와 한 판의 최고 점수(`maxScore`) |
| 새 클래스 | `ArcadeRecord`(엔티티), `ArcadeRecordService`, `ArcadeRecordCreator`, `ArcadeRecordMapper`, `ArcadeRecordController`(+Docs) |
| 바뀐 것 | `ErrorCode` — `ARCADE_SCORE_OUT_OF_RANGE_EXCEPTION`(400) |

점수는 게임마다 뜻이 다르지만 비교 규칙은 하나다: **점수가 높을수록, 같으면 빠를수록 좋은 기록.**

| 게임 | 점수 | maxScore |
| --- | --- | --- |
| `HTTP_STATUS`, `PORT` | 맞힌 문제 수 | 10 |
| `MINESWEEPER_BEGINNER` (9×9, 지뢰 10) | 연 칸 수 | 71 |
| `MINESWEEPER_INTERMEDIATE` (16×16, 지뢰 40) | 연 칸 수 | 216 |
| `MINESWEEPER_EXPERT` (30×16, 지뢰 99) | 연 칸 수 | 381 |

지뢰찾기는 점수가 maxScore면 깬 판이다. 그래서 깬 판 중 가장 빠른 판이, 아직 깬 적이 없으면 칸을 가장 많이 연 판이 최고 기록이 된다.

## 흐름

```
POST /api/games/arcade/records { game, score, elapsedMs }
 → ArcadeRecordController.saveRecord()
      @Valid: game 없음·점수 음수·시간 0 이하 → 400 INVALID_INPUT_EXCEPTION
      없는 game 이름 → 400
 → ArcadeRecordService.saveRecord()
      ① validateScore: 점수가 0~maxScore 밖 → 400 ARCADE_SCORE_OUT_OF_RANGE_EXCEPTION
      ② createIfAbsent: 처음 끝낸 게임이면 빈 기록을 따로 커밋해 만든다 (ArcadeRecordCreator)
      ③ findByMemberIdAndGameForUpdate: 그 행을 잠그고 읽는다
      ④ ArcadeRecord.addPlay: 판 수 +1, 최고 기록보다 좋으면 바꾼다
 → 200 { record, newBest }

GET /api/games/arcade/records/me
 → ArcadeRecordService.getMyRecords(): ArcadeGame 순서대로 5개. 없는 게임은 playCount 0, best* null
비로그인 → 401 UNAUTHORIZED_EXCEPTION (둘 다)
```

## 핵심 메서드

### `ArcadeRecord.addPlay()`

- 하는 일: 판 수를 하나 올리고, 이번 판이 최고 기록보다 좋으면 바꾼 뒤 바뀌었는지 돌려준다.
- 왜: 비교 규칙(점수 우선, 같으면 시간)을 엔티티 한 곳에 둬서 게임이 늘어도 규칙을 한 곳만 고친다.

```java
playCount++;
if (!isBetterThanBest(score, elapsedMs)) {
    return false;
}
bestScore = score;
```

### `ArcadeRecordService.saveRecord()`

- 하는 일: 점수 범위를 확인하고, 행이 없으면 만들고, 잠근 뒤 판을 더한다.
- 왜: 같은 게임 판이 동시에 끝나면(탭 두 개) 판 수가 빠지거나 최고 기록이 덮일 수 있어서 비관적 잠금(`PESSIMISTIC_WRITE`, 읽는 순간 행을 잠가 다른 요청이 기다리게 함)으로 읽는다. 잠금을 빼면 `ArcadeRecordConcurrencyTest`가 실패하는 것을 확인했다.

```java
validateScore(game, request.getScore());
createIfAbsent(memberId, game);
ArcadeRecord record = arcadeRecordRepository.findByMemberIdAndGameForUpdate(memberId, game).orElseThrow();
boolean newBest = record.addPlay(request.getScore(), request.getElapsedMs(), LocalDateTime.now());
```

### `ArcadeRecordCreator.create()`

- 하는 일: 처음 끝낸 게임의 빈 기록을 `REQUIRES_NEW`(부른 쪽과 별개인 새 트랜잭션)로 만들고 바로 커밋한다.
- 왜: 대장간 `ForgeProfileCreator`와 같은 이유다. `insert … on duplicate key update`는 같은 회원의 첫 요청이 동시에 오면 교착될 수 있다. 그냥 insert하고 곧바로 커밋하면 늦은 쪽은 중복 키 오류만 받고, 서비스가 그 오류를 받아 이미 만들어진 행을 쓴다.

## 헷갈리기 쉬운 것

- 점수와 시간은 브라우저가 보낸 값을 믿는다. 남과 겨루지 않는 내 기록이라 판을 서버에서 다시 확인하지 않고, 그 게임에서 낼 수 없는 점수만 막는다.
- `ArcadeRecordControllerTest`에는 `@Transactional`을 붙이지 않았다. `ArcadeRecordCreator`가 따로 커밋한 행은 테스트 트랜잭션을 되돌려도 남기 때문에, 끝나면 기록과 회원을 직접 지운다.
- `ArcadeGame.maxScore`의 문제 수·판 크기는 프론트 게임 화면(FE #217의 `quiz.ts`, `minesweeper.ts`)과 같아야 한다.

## 한계·다음 이슈

- 랭킹은 없다. 나중에 랭킹을 만든다면 브라우저가 보낸 점수를 믿는 지금 방식은 바꿔야 한다.
- 판마다 남기지 않고 최고 기록만 둬서 "최근 판 목록"은 보여 줄 수 없다.
