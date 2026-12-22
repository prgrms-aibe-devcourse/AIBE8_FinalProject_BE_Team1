# #285 천년의 대장간 프로필·출석

- 이슈: #285 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

`GET /api/forge/me`로 내 대장간 정보를 보고(처음 오면 프로필과 첫 무기를 만든다), `POST /api/forge/attendance`로 하루 한 번 출석 골드를 받는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/forge/me` — `{ nickname, gold, attendedToday, attendanceStreak, representativeWeaponId, duelWins, duelDraws, duelLosses, remainingDuels }` |
| API | `POST /api/forge/attendance` — `{ reward, attendanceStreak, gold }`. 오늘 이미 출석했으면 409 `FORGE_ALREADY_ATTENDED_EXCEPTION` |
| 새 클래스 | `ForgeProfileService`(내 정보·출석·`lockProfile`), `ForgeProfileCreator`(빈 프로필을 따로 커밋해서 만들기), `ForgeProfileMapper`, `ForgeProfileResponse`, `ForgeAttendanceResponse` |
| 바뀐 것 | `ForgeProfile` — `attend`, `hasAttendedOn`, `remainingDuels`, `changeRepresentative`. `Weapon`·`Discovery` — 생성자. `ForgeProfileRepository` — `existsByMemberId`, `findByMemberIdForUpdate`. `WeaponRepository.existsByMemberId`. ErrorCode `FORGE_ALREADY_ATTENDED_EXCEPTION` |

## 흐름

```
GET /api/forge/me · POST /api/forge/attendance → ForgeController (로그인 안 하면 401)
     → ForgeProfileService.lockProfile(memberId)
          ① 프로필이 없으면(잠그지 않는 조회) ForgeProfileCreator.create — 따로 커밋
             동시에 온 다른 요청이 먼저 만들었으면 중복 키 오류 → 그 행을 쓴다
          ② 프로필 행을 잠근다 (select … for update)
          ③ 무기 행이 하나도 없으면 첫 무기: +1 일반 무기(종류 무작위) → 대표 무기, 도감 한 칸
     → /me: ForgeProfileMapper.toResponse(오늘 = 한국 날짜)
     → /attendance: ForgeProfile.attend(오늘)
          오늘 이미 출석 → 409 FORGE_ALREADY_ATTENDED_EXCEPTION
          어제도 출석 → 연속 +1, 아니면 1부터. 200,000G, 연속 7·14·21…일째는 +100,000G
```

## 핵심 메서드

### `ForgeProfileService.lockProfile()`

- 하는 일: 골드가 오가는 모든 요청의 시작. 프로필 행을 잠가서 같은 회원의 요청을 하나씩 처리한다 (출석을 빠르게 두 번 눌러도 한 번만 받는다)
- 왜 잠그지 않는 조회를 먼저 하나: 없는 행을 `select … for update`로 먼저 잠그면 그 자리(gap)가 잠겨서, 프로필을 만드는 insert가 자기 트랜잭션의 잠금을 기다리다 시간이 다 된다
- 첫 방문 판단: 무기 행이 하나도 없으면 처음 온 것이다. 대표 무기는 팔 수 없고, 부서지거나 각성한 무기도 행이 남는다

```java
if (!forgeProfileRepository.existsByMemberId(memberId)) {
    createProfile(memberId);
}
ForgeProfile profile = forgeProfileRepository.findByMemberIdForUpdate(memberId).orElseThrow();
```

### `ForgeProfileCreator.create()`

- 하는 일: 빈 프로필을 `REQUIRES_NEW`(부른 쪽과 다른 새 트랜잭션)로 insert하고 곧바로 커밋한다
- 왜 `insert … on duplicate key update`가 아닌가: 같은 회원 요청 8개를 동시에 보냈더니 7개가 교착(deadlock)으로 실패했다. 기다리던 트랜잭션들이 같은 행의 공유 잠금을 쥔 채 서로 쓰기 잠금을 기다린다. 그냥 insert하면 기다리던 쪽은 중복 키 오류만 받고 잠금을 더 요청하지 않는다
- 중복 키 오류(`DataIntegrityViolationException`)는 "이미 있다"는 정상 결과라 부른 쪽이 받아서 그 행을 쓴다. 새 트랜잭션이라 부른 쪽 트랜잭션은 되돌아가지 않는다

## 다른 사람이 쓰는 법

- 다음 대장간 기능(무기고·강화·결투)은 골드를 바꾸기 전에 `ForgeProfileService.lockProfile(memberId)`로 시작한다

## 헷갈리기 쉬운 것

- `@Transactional(propagation = Propagation.REQUIRES_NEW)`: 부른 쪽 트랜잭션을 잠시 멈추고 새 트랜잭션을 열어 따로 커밋·롤백한다. 같은 클래스 안에서 부르면 적용되지 않아서 `ForgeProfileCreator`를 따로 뒀다
- "하루"는 한국 시간 자정 기준이다 (`ZoneId.of("Asia/Seoul")`). 서버 시간대와 상관없다

## 한계·다음 이슈

- `ForgeProfileServiceTest`처럼 `@Transactional` 테스트에서도 빈 프로필은 따로 커밋돼서 테스트가 끝나도 DB에 남는다 (회원·무기는 되돌아간다). 회원 id는 다시 쓰이지 않아 다른 테스트와 겹치지 않는다
- 다음 이슈: 무기고·강화 (무기 목록·만들기·강화·각성·팔기·대표 무기·추억의 서고)

## 확인

- 별도 DB(`teum_285`)에서 `./gradlew build` 통과 (테스트 881개)
- 동시성 테스트: 같은 회원으로 8개를 동시에 보내도 프로필·첫 무기 하나, 출석은 한 번. 프로필 잠금(`@Lock`)을 빼면 두 테스트 모두 실패하는 것을 확인했다
- 앱을 띄워 요청: 로그인 없이 401 → 처음 `/me` 골드 0·대표 무기 있음 → 출석 200,000G → 다시 출석 409 → `/me` 골드 200,000·`attendedToday: true`. DB에 무기 1자루(`CRESCENT`, +1, 전투력 100)와 도감 한 칸
