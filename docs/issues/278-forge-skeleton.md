# #278 천년의 대장간 뼈대 (규칙·엔티티·테이블·규칙표 API)

- 이슈: #278 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

시제품(`millennium-forge`)의 무기 강화 게임 규칙·enum·확률 계산을 `domain/game/forge`로 옮기고, 테이블 4개와 `GET /api/forge/catalog`(규칙표)를 만들었다. 결투는 오늘 정한 규칙(전투력 × 운 ±5%, 무승부, 보상 배수)으로 바꿨다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 테이블 | `forge_profile`(회원 unique, 골드·출석·대표 무기·결투 승무패·하루 횟수), `forge_weapon`, `forge_discovery`(회원·종류·모습 unique), `forge_duel`. `V20261222_1600__create_forge_tables.sql` |
| API | `GET /api/forge/catalog` — `{ kinds, rarities(enhanceTable), forgeCost, attendanceGold, streakBonusGold, streakBonusDays, weaponLimit, chanceTotal, duel: { limitPerDay, defenseRewardLimitPerDay, luckPercent, rewards, winRewardPercents } }`. 로그인 안 하면 401 |
| 새 클래스 | enums `WeaponKind`(18종) · `WeaponType` · `Rarity` · `WeaponStatus` · `EnhanceResult` · `DuelResult`. service `ForgeRule`(숫자표·공식) · `ForgeDice`(확률 계산) · `ForgeCatalogService`. entity `ForgeProfile` · `Weapon` · `Discovery` · `Duel`. 빈 리포지토리 4개. `ForgeCatalogMapper`, `ForgeController(Docs)` |
| 바뀐 것 | `CLAUDE.md`·`docs/CONVENTION.md` — "엔티티 하나당 패키지 하나" 문장을 지웠다 (대장간은 게임 하나 안에 엔티티 4개). `CONVENTION.md` 테이블 목록에 대장간 추가 |

## 시제품에서 바꾼 것

- 3합 가위바위보(`DuelMove`·`DuelRound`·방어 전술)는 옮기지 않았다. `WeaponType`의 특기 수도 뺐다
- 결투: 점수 = 대표 무기 전투력 × 운(0.95~1.05). 점수는 `decimal(10,2)`로 남기고 저장한 값끼리 비교한다. 같으면 무승부
- 친구가 없으면 AI 대신 더미와 겨룬다. 더미는 저장하지 않아서 `forge_duel.defender_id`와 상대 무기 정보가 `NULL`이다
- 보상: 무승부는 승의 70%, 패는 승의 20%(시제품과 같은 값). 이겼을 때 전투력 차이 배수(`ForgeRule.winRewardPercent`)를 곱한다
- 초대 칼럼·초대 보상은 친구 도메인 이후로 미뤘다 (ERD에는 `invited_by`·`invite_count`가 있다)
- 엔티티에는 필드만 두고 동작 메서드(출석, 강화 등)는 쓰는 기능 이슈에서 넣는다

## 흐름

```
GET /api/forge/catalog → ForgeController.getCatalog
     로그인 안 함 → 401
     → ForgeCatalogService.getCatalog — 서버가 뜰 때 ForgeCatalogMapper.toResponse로 한 번 만든 응답
     → 200
```

## 핵심 메서드

### `ForgeRule.winRewardPercent()`

- 하는 일: 이겼을 때 상대가 나보다 몇 단계 높았는지에 따라 보상 배수를 준다 (2↑ 200%, 1↑ 150%, 같음 100%, 1↓ 70%, 2↓ 50%, 3↓ 이하 30%)
- 왜 단계 대신 전투력 비율로 세나: 희귀도가 다르면 단계 숫자를 비교할 수 없다. 한 단계가 전투력 1.05배라서 비율을 1.05배 단위로 바꿔 센다 (일반 +20과 에픽 +10은 한 단계 차이)

```java
static int levelGap(int myPower, int opponentPower) {
    return (int) Math.round(Math.log((double) opponentPower / myPower) / Math.log(POWER_PER_LEVEL));
}
```

### `ForgeDice`

- 하는 일: 강화 결과·희귀도·무기 종류·결투 운을 서버에서 굴린다. 강화는 0~999 중 하나를 뽑아 확률표(천분율: 1000 = 100%)의 어느 구간에 드는지로 정한다
- 왜 `SecureRandom`인가: 여러 요청이 같은 객체를 동시에 쓴다. `SecureRandom`은 스레드에 안전하다. 테스트는 package-private 생성자로 정해진 값을 내는 난수를 넣는다
- 운의 폭 ±5%: 2단계 낮은 쪽이 운이 가장 좋고 상대가 가장 나쁘면 겨우 이기고, 3단계 차이는 못 뒤집는다 (`ForgeRuleTest`로 확인)

## 헷갈리기 쉬운 것

- `ForgeDice`는 생성자가 두 개다. Spring은 `@Autowired`가 없으면 인자 없는 생성자로 만든다
- `Math.clamp(값, 최소, 최대)`: Java 21에 생긴 메서드. 범위 밖이면 끝 값으로 맞춘다

## 한계·다음 이슈

- 다음 이슈: 프로필·출석 → 무기고·강화 → 랭킹(한 사람당 대표 무기 하나)·도감 → 더미 결투 → 친구 결투·방어 보상·초대 보상
- 출석·결투 "하루"의 기준 시간대(한국 자정)는 출석 이슈에서 정한다

## 확인

- 별도 DB(`teum_278`)에서 `./gradlew build` 통과 (테스트 838개, `ddl-auto: validate`로 엔티티와 테이블이 맞는다)
- 앱을 띄워 `GET /api/forge/catalog`: 로그인 없이 401, 로그인하면 무기 18종·희귀도 3개(강화표 19단계)·결투 규칙
