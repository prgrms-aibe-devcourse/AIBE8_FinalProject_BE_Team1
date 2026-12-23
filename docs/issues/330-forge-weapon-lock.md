# #330 대장간 무기 잠금과 무기고 순서 고정

- 이슈: #330 · 담당: Luvys99 · 작성일: 2026-12-23

## 한 줄 요약

무기를 잠그면 팔 수 없고, 무기고 목록은 만든 순서로 고정되어 연달아 팔아도 섞이지 않는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `PUT`·`DELETE /api/forge/weapons/{weaponId}/lock` (204) — 잠그기·풀기 |
| API | 무기 응답에 `locked`. 잠근 무기를 팔면 409 `FORGE_WEAPON_LOCKED_EXCEPTION` |
| API | `GET /api/forge/weapons`의 순서: 전투력 높은 순 → **만든 순** |
| DB | `V20261223_2100__forge_weapon_lock.sql` — `forge_weapon.locked` 칸. 원래 있던 무기는 풀린 상태 |

## 흐름

```
POST /api/forge/weapons/{weaponId}/sell → ForgeWeaponService.sell()
     ① 프로필 행을 잠근다 (같은 회원의 요청을 한 번에 하나씩 처리)
     ② 내 무기고에 없는 무기면 404
     ③ 잠근 무기면 409, 골드와 무기는 그대로
     ④ 대표 무기였으면 다음 대표를 정하고, 무기를 지우고, 골드를 준다
```

## 핵심 메서드

### `ForgeWeaponService.lock(memberId, weaponId)` · `unlock(...)`

- 하는 일: 무기의 `locked`를 바꾼다. 이미 잠겨 있어도 204
- 왜: 팔기와 똑같이 프로필 행을 먼저 잠근다. 잠그기와 팔기가 같은 순간에 와도 차례로 처리된다

```java
forgeProfileService.lockProfile(memberId);
getActiveWeapon(memberId, weaponId).lock();
```

### `WeaponRepository.findAllByMemberIdAndStatusOrderByIdAsc`

- 하는 일: 무기고 목록을 만든 순서로 준다
- 왜: 화면은 새 무기를 맨 뒤에 붙이는데 서버는 전투력 순으로 줘서, 하나를 팔고 다시 받으면 줄이 재배치됐다. 그때 센 무기가 누르던 자리로 올라와 팔렸다

## 헷갈리기 쉬운 것

- 잠금은 **파는 것만** 막는다. 강화하다 부서지는 것은 막지 못한다
- 다음 대표 무기를 고를 때는 지금도 전투력 순(`...OrderByPowerDescIdAsc`)을 쓴다. 목록 순서와 다르다
- `lockProfile`(DB 행 잠금)과 `lock`(무기 잠금)은 이름만 비슷하고 다른 것이다

## 한계·다음 이슈

- 화면 저장소 # 함께 배포한다. 백엔드가 먼저 나가야 한다
