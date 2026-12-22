# #292 천년의 대장간 랭킹·도감

- 이슈: #292 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

`GET /api/forge/ranking`으로 한 사람당 대표 무기 하나씩 전투력 순 랭킹을, `GET /api/forge/collection`으로 내 도감(모은 칸과 전체 칸 수)을 준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/forge/ranking?nickname=&page=0` — `{ rankers: [{ rank, nickname, kind, rarity, name, level, power }], hasNext }`. 한 쪽에 20명, `page`가 음수면 400 |
| API | `GET /api/forge/collection` — `{ discovered: [{ kind, tier }], total }` |
| 새 클래스 | `ForgeRankingService`, `ForgeRankingMapper`, `ForgeRankRow`(랭킹 한 줄), `ForgeRankingResponse`, `ForgeCollectionResponse` |
| 바뀐 것 | `WeaponRepository.findRanking`·`findRankingOf`, `DiscoveryRepository.findAllByMemberIdOrderByIdAsc`, `ForgeDiscoveryService.getCollection` |

## 흐름

```
GET /api/forge/ranking → ForgeController.getRanking (로그인 안 하면 401, page < 0 → 400)
     → ForgeRankingService.getRanking(nickname, page)
          MemberService.findWithdrawnIds — 탈퇴한 회원은 순위를 매기기 전에 뺀다
          nickname이 비었으면 WeaponRepository.findRanking — 전체 랭킹 한 쪽
          있으면 MemberService.findIdsByNicknameContaining → 없으면 빈 목록
                 → WeaponRepository.findRankingOf — 전체 순위 그대로, 그 회원들만
          → MemberService.findNicknames → ForgeRankingMapper.toRanker (무기 이름 = 종류 × 단계)
     → 200
```

## 핵심 메서드

### `WeaponRepository.findRanking()`

- 하는 일: `forge_profile`의 대표 무기와 `forge_weapon`을 이어(join) 한 사람당 한 줄로 만든 뒤 `row_number()`로 순위를 매긴다
- 순서: 전투력 내림차순 → 지금 단계에 오른 시각(`level_reached_at`) 오름차순 → 회원 id
- 왜 대표 무기인가: 결투에 들고 나가는 무기와 같은 무기로 겨루게 하려고. 대표가 아닌 더 센 무기는 랭킹에 쓰이지 않는다
- 대표 무기가 부서진 회원(대표 무기 없음)은 join에서 빠진다

```sql
from forge_profile p
join forge_weapon w on w.id = p.representative_weapon_id
where w.status = 'ACTIVE'
  and (:noneExcluded or p.member_id not in (:excludedIds))
```

### `ForgeDiscoveryService.getCollection()`

- 전체 칸 수 = `WeaponKind` 수 × 모습 4가지. 무기 종류를 늘리면(디자인 작업 중) 코드를 고치지 않아도 따라 는다

## 헷갈리기 쉬운 것

- 순위 계산·탈퇴 회원 빼기·닉네임 검색은 오목 랭킹(#281)과 같은 방식이다. 빈 목록이 `not in (null)`이 되는 문제도 같은 `:noneExcluded`로 건너뛴다

## 한계·다음 이슈

- 무기 종류 확장(희귀·에픽·레전더리 전용 무기)은 디자인이 나오면 따로 한다
- 다음 이슈: 더미 결투 (`POST /api/forge/duels`, 결투 기록)

## 확인

- 별도 DB(`teum_292`)에서 `./gradlew build` 통과 (테스트 922개. `ForgeRankingServiceTest` 7개, `ForgeDiscoveryServiceTest` 2개 새로)
- 앱을 띄워 요청: 로그인 없이 401 → 회원 세 명 중 첫 무기를 +5까지 올린 "랭킹대장이"가 1위, 전투력이 같은 둘은 먼저 오른 순 → "대장삼" 검색은 3위 한 줄 → `page=-1` 400 → 도감 `{"discovered":[{"kind":"KNIGHT","tier":0}],"total":72}`
