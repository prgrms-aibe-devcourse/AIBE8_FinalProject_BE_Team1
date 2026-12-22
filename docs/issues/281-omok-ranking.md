# #281 오목 승수 랭킹 (전적 테이블 이름 정리)

- 이슈: #281 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

`game_record`를 오목 전용 이름 `omok_record`로 바꾸고, 회원별 승·패·무를 담는 `omok_stat`을 판이 끝날 때 함께 올려서 `GET /api/games/records/ranking`으로 승수 랭킹과 닉네임 검색을 준다. 탈퇴한 회원은 랭킹에서 뺀다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 테이블 | `game_record` → `omok_record` (인덱스 이름도 `omok_record`로). `omok_stat` 새로 만듦 (회원 unique, 승·패·무, 지금 승 수에 오른 시각 `win_reached_at`). 지금까지 쌓인 기록으로 처음 값을 채운다. `V20261222_1500__rename_game_record_and_create_omok_stat.sql` |
| API | `GET /api/games/records/ranking?nickname=&page=0` — `{ rankers: [{ rank, nickname, wins, losses, draws, winRate }], hasNext }`. 한 쪽에 20명, `page`가 음수면 400 `INVALID_INPUT_EXCEPTION` |
| 새 클래스 | `OmokStat`, `OmokStatRepository`, `OmokRankRow`(랭킹 한 줄), `OmokRankingResponse` |
| 바뀐 것 | `GameRecord` → `OmokRecord`, `GameRecordRepository` → `OmokRecordRepository`. 회원 입장의 결과 판정을 매퍼에서 `OmokRecord.resultOf`로 옮김. `GameRecordService.save` — 기록과 두 사람의 `omok_stat`을 한 트랜잭션에서. `getPlayer`(내 전적·`MATCHED`) — 기록을 매번 세던 쿼리(`countByMemberId`, `GameRecordCount`) 대신 `omok_stat`을 읽는다. `MemberService.findIdsByNicknameContaining`·`findWithdrawnIds` 추가 |

## 흐름

```
판이 끝남 → OmokBoardPublisher.publish → GameRecordService.save (트랜잭션 하나)
          ① omok_record에 한 줄
          ② 흑·백 중 회원 id가 작은 사람부터
             omok_stat 행이 없으면 0승 0패 0무로 만든다 (insert … on duplicate key)
             → 그 행을 잠그고 읽어서(PESSIMISTIC_WRITE) 결과 하나를 더한다. 이기면 win_reached_at = 판이 끝난 시각
          저장 실패 처리는 #271과 같다 (BOARD는 보내고 실패를 던진다)

GET /api/games/records/ranking → GameRecordController.getRanking
     page < 0 → 400 INVALID_INPUT_EXCEPTION, 로그인 안 함 → 401
     → GameRecordService.getRanking(nickname, page)
          MemberService.findWithdrawnIds — 탈퇴한 회원은 순위를 매기기 전에 뺀다
          nickname이 비었으면 OmokStatRepository.findRanking — 전체 랭킹 한 쪽
          있으면 MemberService.findIdsByNicknameContaining → 없으면 빈 목록
                 → OmokStatRepository.findRankingOf(회원 id들) — 전체 랭킹의 순위 그대로, 그 회원들만
          → MemberService.findNicknames로 닉네임 → GameRecordMapper.toRanker (승률 계산)
     → 200 { rankers, hasNext }
```

## 핵심 메서드

### `OmokStatRepository.findRanking()` / `findRankingOf()`

- 하는 일: `row_number() over (order by …)`(MySQL 창 함수: 정렬한 순서대로 1, 2, 3… 번호를 붙인다)로 전체 랭킹 순위를 매긴 뒤, 한 쪽만 또는 찾은 회원만 꺼낸다
- 순서: 승 수 내림차순 → 둔 판 수 오름차순 → `win_reached_at`이 있는 사람 먼저, 이른 순 → 회원 id
- 왜 승률 대신 판 수로 비교하나: 승 수가 같으면 둔 판이 적을수록 승률이 높다. 나눗셈을 쓰면 소수 반올림 때문에 다른 승률이 같게 나올 수 있다
- 왜 검색도 창 함수 안에서 거르나: 검색 결과에 1, 2, 3을 새로 매기지 않고 전체 랭킹에서의 순위를 보여 주려고
- 왜 탈퇴한 회원을 순위 매기기 전에 빼나: 결과에서만 빼면 그 자리 번호가 비어서 뒤 사람들이 한 칸씩 밀려 보인다

```sql
row_number() over (
    order by s.win_count desc,
             s.win_count + s.lose_count + s.draw_count asc,
             s.win_reached_at is null, s.win_reached_at asc,
             s.member_id asc) as ranking
```

### `GameRecordService.save()`

- 하는 일: 기록 한 줄을 남기고, 두 사람의 `omok_stat`에 결과를 하나씩 더한다
- 왜 행을 먼저 만들고 잠그나: 같은 회원의 두 판이 동시에 끝나면 둘 다 "0승"을 읽고 1승으로 덮어쓸 수 있다. 잠그고 읽으면 하나씩 차례로 더한다. 행 만들기는 `on duplicate key`라 동시에 처음 끝나도 행이 하나만 생긴다 (`SubscriptionCountRepository`와 같은 방식)
- 왜 회원 id 순서로 잠그나: A·B 판과 B·A 판이 동시에 끝나 서로 반대 순서로 잠그면 서로를 기다리다 멈춘다(교착)

```java
OmokRecord record = omokRecordRepository.save(new OmokRecord(result));
Stream.of(record.getBlackMemberId(), record.getWhiteMemberId())
        .sorted()
        .forEach(memberId -> addToStat(record, memberId));
```

### `MemberService.findIdsByNicknameContaining()`

- 하는 일: 닉네임에 검색어가 들어간 회원 id. 탈퇴한 회원은 뺀다
- 검색어의 `%`·`_`는 Spring Data가 이스케이프해서 글자 그대로 찾는다 (`검색어의_퍼센트는_글자_그대로_찾는다` 테스트)

## 다른 사람이 쓰는 법

- 닉네임으로 회원을 찾을 때 `MemberService.findIdsByNicknameContaining(keyword)`를 쓴다. 일부만 맞아도 찾는다
- 목록에서 탈퇴한 회원을 뺄 때 `MemberService.findWithdrawnIds()`를 쓴다. 복구할 수 있는 2주 안의 회원도 들어간다

## 헷갈리기 쉬운 것

- `~ControllerDocs`의 매개변수 검증: `@PositiveOrZero`를 컨트롤러가 아니라 `GameRecordControllerDocs.getRanking`에 붙였다. 인터페이스를 구현한 메서드가 매개변수 제약을 다시 붙이면 Bean Validation이 `ConstraintDeclarationException`(500)을 던진다. Spring은 인터페이스에 붙은 매개변수 어노테이션도 읽어서 검증한다
- 빈 목록과 `not in`: Hibernate는 빈 목록 매개변수를 `not in (null)`로 보낸다. SQL에서 이 조건은 어느 행에도 참이 아니라서 모든 행이 빠진다. 그래서 뺄 회원이 없으면 `:noneExcluded`로 조건을 건너뛴다
- `Slice`(전체 개수를 세지 않는 쪽): 20명을 달라고 하면 21명을 읽어서 `hasNext`만 알려 준다. 전체 쪽 수는 없다

## 한계·다음 이슈

- 이긴 적이 없는 회원끼리는 승률이 모두 0이라, 판을 적게 둔(덜 진) 사람이 위다
- 랭킹은 요청마다 `omok_stat` 전체에 순위를 매기고, 탈퇴한 회원 id를 모두 읽는다. 회원이 많아지면 순위를 저장해 두거나 Redis 정렬 집합을 쓴다

## 확인

- 별도 DB(`teum_281`)에 dev 상태 테이블을 만들고 `game_record`에 4판을 넣은 뒤 마이그레이션: 손으로 센 승·패·무와 `win_reached_at`이 그대로 옮겨졌다
- `./gradlew build` 통과 (테스트 828개)
- 앱을 띄워 `GET /api/games/records/ranking`: 로그인 없이 401, 전체 랭킹 200, 맞는 닉네임이 없으면 빈 목록, `page=-1`이면 400
- 탈퇴하면 랭킹에서 빠지고 그 아래 사람의 순위가 한 칸 당겨진다 (`탈퇴한_회원은_랭킹에서_빠지고_뒤_사람의_순위가_당겨진다`)
