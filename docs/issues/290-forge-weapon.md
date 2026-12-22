# #290 천년의 대장간 무기고·강화

- 이슈: #290 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

무기 목록·추억의 서고를 보고, 무기를 만들고(500G)·강화하고·각성하고·팔고·대표 무기를 바꿀 수 있다. +10부터 강화 성공 확률은 0.9배로 낮췄다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/forge/weapons` 무기고 · `GET /api/forge/memories` 추억의 서고 · `POST /api/forge/weapons` 만들기 |
| API | `POST /api/forge/weapons/{weaponId}/enhance` 강화 · `/awaken` 각성 · `/sell` 팔기 · `PUT /api/forge/weapons/{weaponId}/representative` 대표 무기 (204) |
| 새 클래스 | `ForgeWeaponService`, `ForgeDiscoveryService`(도감 칸 남기기), `ForgeWeaponMapper`, 응답 `ForgeWeaponResponse`·`ForgeWeaponResultResponse`·`ForgeEnhanceResponse`·`ForgeSellResponse` |
| 바뀐 것 | `ForgeRule.chancesAt` — +10부터 성공 확률 × 0.9 (`HIGH_LEVEL_SUCCESS_PERCENT`). `Weapon` — 단계 올리기·내리기·부서지기·각성, 이름·모습 번호. `ForgeProfile` — 골드 쓰기·받기. `ForgeProfileService`의 첫 무기 도감 등록을 `ForgeDiscoveryService`로 |
| ErrorCode | `FORGE_NOT_ENOUGH_GOLD`(409) · `FORGE_WEAPON_NOT_FOUND`(404) · `FORGE_WEAPON_LIMIT`(409) · `FORGE_WEAPON_MAX_LEVEL`(409) · `FORGE_WEAPON_NOT_AWAKENABLE`(409) · `FORGE_REPRESENTATIVE_WEAPON_SELL`(409), 모두 `_EXCEPTION`으로 끝난다 |

## 흐름

```
POST /api/forge/weapons/{weaponId}/enhance → ForgeController.enhance (로그인 안 하면 401)
     → ForgeWeaponService.enhance
          ① ForgeProfileService.lockProfile — 프로필 행을 잠근다 (같은 회원 요청은 하나씩)
          ② 내 무기고에 있는 무기인지 (남의 무기·부서진 무기·각성한 무기 → 404)
             +20이면 409 FORGE_WEAPON_MAX_LEVEL_EXCEPTION
          ③ 비용을 낸다 (모자라면 409 FORGE_NOT_ENOUGH_GOLD_EXCEPTION)
          ④ ForgeDice.rollEnhance → SUCCESS +1 / KEEP / DOWN -1 / DESTROY
             부서진 게 대표 무기면 대표 무기 = null
          ⑤ 새 모습(+6·+11·+16)에 올랐으면 ForgeDiscoveryService.discover
     → 200 { result, weapon, gold, tierChanged, newDiscovery }
```

## 핵심 메서드

### `ForgeWeaponService.enhance()`

- 하는 일: 위 흐름. 비용은 결과와 상관없이 낸다
- 왜 프로필 행을 잠그나: 같은 무기를 빠르게 여러 번 눌러도 요청마다 한 번씩 차례로 처리된다. 잠금을 빼면 8개 동시 요청 중 일부의 비용이 덮어써져 덜 빠진다 (`ForgeWeaponConcurrencyTest`로 확인)

### `ForgeRule.chancesAt()`

- 하는 일: 희귀도·단계에 따른 {성공, 유지, 하락, 파괴} 천분율
- +10부터 성공에 0.9배: 출석을 200,000G로 올린 만큼 +20까지 걸리는 기간을 늘린다. 줄어든 성공만큼 유지가 늘고, 하락·파괴는 그대로다 (에픽 +10: 45% → 40.5%, +19: 15% → 13.5%)

```java
int baseSuccess = level >= HIGH_LEVEL ? percentOf(base[0], HIGH_LEVEL_SUCCESS_PERCENT) : base[0];
```

### `ForgeWeaponService.awaken()`

- +20 일반·희귀 무기만. 같은 종류(검·도끼·지팡이)의 에픽이 일반이면 +10, 희귀면 +13으로 생긴다 (각성 전보다 전투력이 조금 높다)
- 원래 무기는 `AWAKENED`로 추억의 서고에 남고, 대표 무기였으면 새 에픽이 대표 무기가 된다

## 다른 사람이 쓰는 법

- 무기를 얻는 기능이 더 생기면 `ForgeDiscoveryService.discover(weapon)`로 도감에 남긴다 (부르는 쪽이 `lockProfile`로 잠근 상태여야 한다)

## 헷갈리기 쉬운 것

- 팔기는 무기 행을 지워서 추억의 서고에도 남지 않는다. 대표 무기는 팔 수 없어서, 한 번이라도 온 회원에게는 무기 행이 늘 남는다 (#285의 "처음 왔는지" 판단이 이것에 기댄다)
- 대표 무기가 부서지면 대표 무기가 없는 상태가 된다. 다음에 만든 무기가 대표 무기가 되고, 무기고에서 직접 고를 수도 있다

## 한계·다음 이슈

- 다음 이슈: 랭킹(한 사람당 대표 무기 하나)·도감 조회 (`GET /api/forge/ranking`, `GET /api/forge/collection`)
- 대표 무기가 없을 때 결투를 막는 처리는 결투 이슈에서

## 확인

- 별도 DB(`teum_290`)에서 `./gradlew build` 통과 (테스트 910개)
- `ForgeWeaponServiceTest`(난수를 정한 ForgeDice로 네 가지 결과·각성·팔기·대표 무기·404·409), `ForgeWeaponConcurrencyTest`: 프로필 잠금(`@Lock`)을 빼면 실패, 되돌리면 통과
- 앱을 띄워 요청: 로그인 없이 401 → 골드 없이 만들기 409 → 출석 200,000G → 만들기(199,500G, 도감에 새로 남음) → 강화 5번(SUCCESS 4·KEEP 1, 비용 100·180·300·300·460) → 대표 무기 팔기 409 → 대표 무기 바꾸기 204 → 첫 무기 팔기 200G → 없는 무기 404 → +5 각성 409
