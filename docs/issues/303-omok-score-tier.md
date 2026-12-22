# #303 오목 점수·티어·연승

- 이슈: #303 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

판이 끝날 때 점수와 연승을 같이 올린다. 점수로 정한 티어(칭호)를 매칭 상대 정보, 내 전적, 랭킹에 보여 주고, 랭킹은 점수 순으로 바꾼다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| DB | `omok_stat`에 `score`(기본 1000), `win_streak`, `best_win_streak` 추가 (`V20261222_1930`). 기존 기록으로 값을 채운다 |
| 새 클래스 | `OmokTier` — 점수로 정하는 티어 `INTERN` · `JUNIOR` · `MID` · `SENIOR` · `STAFF` · `PRINCIPAL` |
| 바뀐 것 | `OmokStat.add()` — 승 +20, 패 -15(0 밑으로 안 내려감), 무 0. 연승은 지면 0, 무승부는 그대로 |
| 응답 | `GamePlayerResponse`(MATCHED · RESUMED · `GET /api/games/records/me`)에 `score` · `tier` · `winStreak` · `bestWinStreak` |
| 응답 | 랭킹 `Ranker`에 `score` · `tier` · `winStreak` |
| 바뀐 것 | `OmokStatRepository.RANKED` — 점수 > 승 수 > 승률 > 먼저 오른 사람 순 |

## 흐름

```
판이 끝남 (돌 다섯 개 · 기권 · 시간 초과 · 연결 끊김) → OmokBoardPublisher
     → GameRecordService.save()
          ① omok_record에 한 줄
          ② 두 사람의 omok_stat을 잠그고 OmokStat.add(결과)
               승: 승 수 +1, 점수 +20, 연승 +1, 최고 연승 갱신
               패: 패 수 +1, 점수 -15(최소 0), 연승 0
               무: 무 수 +1 (점수·연승 그대로)

MATCHED · RESUMED · 내 전적 → GameRecordService.getPlayer()
     → GameRecordMapper.toPlayer(): tier = OmokTier.of(score)
        둔 판이 없으면 toNewPlayer(): 1000점 JUNIOR

랭킹 → OmokStatRepository.findRanking(): 점수 순 row_number()
     → GameRecordMapper.toRanker(): tier = OmokTier.of(score)
```

## 핵심 메서드

### `OmokStat.add()`

- 하는 일: 한 판의 결과로 승·패·무, 점수, 연승을 한 번에 올린다
- 왜: 이미 판마다 잠그고 고치는 행(`findByMemberIdForUpdate`)이라 같은 자리에서 올리면 동시에 끝난 판도 빠지지 않는다

```java
case LOSS -> {
    loseCount++;
    score = Math.max(0, score - LOSS_SCORE);
    winStreak = 0;
}
```

### `OmokTier.of()`

- 하는 일: 점수가 넘은 가장 높은 티어. 1000점부터 200점 단위다
- 왜: 티어를 저장하지 않고 점수로 그때그때 정해서, 점수가 내려가면 티어도 바로 내려가고 구간을 바꿔도 마이그레이션이 필요 없다

```java
return Arrays.stream(values())
        .filter(tier -> score >= tier.minScore)
        .max(Comparator.comparingInt(tier -> tier.minScore))
        .orElse(INTERN);
```

### 마이그레이션의 연승 채우기

- 하는 일: 판 순서대로 진 판마다 묶음 번호를 올리고(`SUM(lost) OVER`), 묶음별 승 수 중 마지막 것이 지금 연승, 가장 큰 것이 최고 연승이다
- 왜: 기존 회원도 첫 판부터 맞는 연승을 보여 주려고. 점수는 판 순서와 0점 멈춤까지 따지지 않고 `max(0, 1000 + 승×20 - 패×15)`로 채운다

## 다른 사람이 쓰는 법

- 화면은 `tier` 값(`JUNIOR` 등)을 받아 칭호로 바꿔 보여 준다. 구간: `INTERN` ~999 · `JUNIOR` 1000~ · `MID` 1200~ · `SENIOR` 1400~ · `STAFF` 1600~ · `PRINCIPAL` 1800~
- `GamePlayerResponse`와 `Ranker`의 필드 순서가 바뀌었다. JSON은 이름으로 읽으므로 화면에는 필드가 늘어난 것만 보인다

## 실제로 확인한 것

서버를 띄우고 회원 둘이 한 판을 둔 뒤(흑 승) 응답을 봤다.

```
MATCHED black {"nickname":"aahr8f5","score":1000,"tier":"JUNIOR","wins":0,"losses":0,"draws":0,"winStreak":0,"bestWinStreak":0}
흑 GET /api/games/records/me {"nickname":"aahr8f5","score":1020,"tier":"JUNIOR","wins":1,...,"winStreak":1,"bestWinStreak":1}
백 GET /api/games/records/me {"nickname":"bbhr8f5","score":985,"tier":"INTERN","wins":0,"losses":1,...,"winStreak":0,"bestWinStreak":0}
GET /api/games/records/ranking {"rankers":[{"rank":1,...,"score":1020,"tier":"JUNIOR",...,"winStreak":1},{"rank":2,...,"score":985,"tier":"INTERN",...}],"hasNext":false}
```

마이그레이션의 채우기 SQL은 손으로 정한 기록(승승패승승승무승, 70패 등)을 넣은 빈 DB에서 따로 돌려 점수·연승이 손으로 센 값과 같은 것을 확인했다.

## 한계·다음 이슈

- 1000점에서 한 번 지면 985점으로 `INTERN`이 된다. 너무 쉽게 떨어지면 `INTERN` 구간을 내리면 된다
- 기존 회원 점수는 합계로 채워서, 중간에 0점에 닿았던 회원은 실제로 두었을 때보다 점수가 낮을 수 있다
- 연승에 따라 프로필이 달라지는 디자인, 오목판·돌 디자인은 FE에서 한다
