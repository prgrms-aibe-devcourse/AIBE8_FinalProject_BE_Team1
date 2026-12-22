# #300 천년의 대장간 무기 구성 v2 (61종·레전더리·특별)

- 이슈: #300 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

서버 무기를 v1 18종에서 디자인 시안 v2의 61종(검·도끼·지팡이·활·단검 × 일반·희귀·에픽·레전더리·특별)으로 바꾸고, 모습을 5가지로 늘리고, 에픽 +20을 레전더리로 각성할 수 있게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `WeaponKind` — 61종. 무기마다 종류·희귀도·설명·모습 5가지 이름(`forms`)을 갖는다. 기준은 `docs/forge/weapons.md` |
| 바뀐 것 | `WeaponType` — 활(`BOW`)·단검(`DAGGER`) 추가 |
| 바뀐 것 | `Rarity` — 레전더리(전투력 230)·특별(150) 추가. 만들기 확률을 만분율로 (일반 8500 · 희귀 1300 · 에픽 170 · 레전더리 25 · 특별 5). `awakenRarity()` 추가 |
| 바뀐 것 | `ForgeRule` — `FORMS_PER_KIND = 5`, `FORGE_CHANCE_TOTAL = 10_000`, `tierOf`가 +20을 따로 5번째 모습으로 |
| 바뀐 것 | `ForgeDice` — `rollRarity`는 0~9999에서 뽑는다. `rollKind(rarity)`는 그 희귀도 무기 중 하나, `rollKind(type, rarity)`는 각성용 |
| 바뀐 것 | `ForgeWeaponService.awaken` — 같은 종류의 다음 희귀도 무기로 (일반·희귀 → 에픽, 에픽 → 레전더리) |
| API 응답 | `GET /api/forge/catalog` — `kinds[]`의 `epic`·`tierNames`가 `rarity`·`name`·`forms`로 바뀜. `rarities[]`에 `awakenTo`, 최상위에 `forgeChanceTotal` 추가 |
| API 응답 | `GET /api/forge/collection` — `total`이 72 → 305 (61종 × 5모습) |
| 테이블 | `V20261222_1900__forge_weapons_v2.sql` — v1 무기·도감·결투 기록의 code를 v2로 옮긴다 |
| 문서 | `docs/forge/README.md` 3장(서버와 시안이 다른 점)을 지우고 서버 규칙에 v2를 반영 |

## 흐름

```
무기 만들기 POST /api/forge/weapons
     → ForgeWeaponService.forge
          ① ForgeDice.rollRarity — 0~9999 중 하나를 뽑아 희귀도 구간에 맞춘다
          ② ForgeDice.rollKind(rarity) — 그 희귀도의 무기 중 하나 (예: 희귀면 희귀 15종 중 하나)
     → 200 { weapon, gold, ... }

각성 POST /api/forge/weapons/{weaponId}/awaken
     → ForgeWeaponService.awaken
          ① Weapon.isAwakenable — +20이고 다음 희귀도가 있어야 한다 (레전더리·특별·+20 미만은 409)
          ② Rarity.awakenRarity — 일반·희귀 → 에픽, 에픽 → 레전더리
          ③ ForgeDice.rollKind(같은 종류, 다음 희귀도) — 지팡이 레전더리처럼 둘이면 무작위
          ④ 새 무기는 원래 희귀도의 awakenLevel 단계에서 시작 (일반 +10, 희귀 +13, 에픽 +14). 원래 무기는 추억의 서고로
     → 200
```

## 핵심 메서드

### `Rarity.awakenRarity()`

- 하는 일: +20을 각성하면 되는 희귀도를 돌려준다. 각성하지 않으면 `null`
- 왜: v1은 "에픽이 아니면 에픽으로"였다. 레전더리가 생겨서 각성 단계를 희귀도가 직접 알게 했다. `Weapon.isAwakenable`도 이 값이 `null`인지로 판단한다

```java
return switch (this) {
    case COMMON, RARE -> EPIC;
    case EPIC -> LEGENDARY;
    case LEGENDARY, SPECIAL -> null;
};
```

### `ForgeRule.tierOf(level)`

- 하는 일: 단계를 모습 번호로 바꾼다. 0: +1~5, 1: +6~10, 2: +11~15, 3: +16~19, 4: +20
- 왜: v2 시안은 +20을 다 찍은 모습을 따로 그렸다. 그래서 5단계씩 나누지 않고 +20만 따로 뺀다

```java
if (level >= MAX_LEVEL) {
    return FORMS_PER_KIND - 1;
}
return Math.min((level - 1) / LEVELS_PER_TIER, FORMS_PER_KIND - 2);
```

### 마이그레이션 `V20261222_1900__forge_weapons_v2.sql`

- 하는 일: v2에 없는 code(`MOONLIGHT` 등)이거나 희귀도가 맞지 않는 무기를, 같은 종류·같은 희귀도의 v2 무기(시안 순서로 첫 번째)로 옮긴다. 무기 48짝, 도감 12짝, 결투 기록의 도전자·방어자 무기도 같이
- 왜: v2는 무기마다 희귀도가 정해져 있다. v1처럼 "여행자의 검"이 일반·희귀·에픽으로 다 나올 수 없다. 희귀도·단계·전투력은 그대로 둬서 가진 사람의 손해가 없게 했다

```sql
UPDATE `forge_weapon` SET `kind` = 'AZURE' WHERE `kind` = 'WANDERER' AND `rarity` = 'RARE';
UPDATE `forge_weapon` SET `kind` = 'GREATSWORD' WHERE `kind` = 'MOONLIGHT' AND `rarity` = 'COMMON';
```

## 다른 사람이 쓰는 법

- 무기를 바꾸려면 시안 `roster.js`를 먼저 고치고, `docs/forge/weapons-md.mjs`로 `weapons.md`를 다시 뽑고, `WeaponKind`를 맞춘다 (`docs/forge/README.md` 4장)
- 프론트는 규칙표 응답의 이름이 바뀐 것에 맞춘다: `epic` → `rarity`, `tierNames` → `forms`(5개)

## 한계·다음 이슈

- 대장간 프론트 화면 (프론트 저장소, v2 그림을 옮겨서)
- 친구 결투는 친구 도메인이 생긴 뒤
