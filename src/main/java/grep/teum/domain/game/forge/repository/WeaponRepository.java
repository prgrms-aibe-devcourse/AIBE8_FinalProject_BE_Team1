package grep.teum.domain.game.forge.repository;

import grep.teum.domain.game.forge.dto.ForgeRankRow;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.WeaponStatus;
import grep.teum.domain.game.forge.service.ForgeRule;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface WeaponRepository extends JpaRepository<Weapon, Long> {

    // 무기 랭킹: 한 사람당 대표 무기 하나. 계정 보너스를 더한 전투력(ForgeRule.boostedPower와 같은 식) 높은 순, 같으면 그 단계에 먼저 오른 무기가 위.
    // 대표 무기가 없는(부서진) 회원과 탈퇴한 회원(excludedIds)은 순위를 매기기 전에 빼서 뒤 사람들의 순위가 비지 않게 한다.
    // 빈 목록은 not in (null)이 되어 모든 행이 빠지므로, 뺄 회원이 없으면(noneExcluded) 조건을 건너뛴다
    String BOOSTED_POWER = "cast(round(w.power * (" + ForgeRule.POWER_BONUS_TOTAL + " + p.power_bonus) / "
            + ForgeRule.POWER_BONUS_TOTAL + ") as signed)";

    String RANKED = "select p.member_id as memberId, w.kind as kind, w.rarity as rarity, w.level as level, "
            + BOOSTED_POWER + " as power, row_number() over (order by " + BOOSTED_POWER + """
             desc, w.level_reached_at asc, p.member_id asc) as ranking
            from forge_profile p
            join forge_weapon w on w.id = p.representative_weapon_id
            where w.status = 'ACTIVE'
              and (:noneExcluded or p.member_id not in (:excludedIds))""";

    @Query(value = "select * from (" + RANKED + ") r order by r.ranking", nativeQuery = true)
    Slice<ForgeRankRow> findRanking(boolean noneExcluded, Collection<Long> excludedIds, Pageable pageable);

    // 순위는 전체 랭킹에서의 순위 그대로 둔다
    @Query(
            value = "select * from (" + RANKED + ") r where r.memberId in (:memberIds) order by r.ranking",
            nativeQuery = true)
    Slice<ForgeRankRow> findRankingOf(
            Collection<Long> memberIds, boolean noneExcluded, Collection<Long> excludedIds, Pageable pageable);

    // 무기고: 만든 순. 강화하거나 팔아도 남은 무기의 순서가 바뀌지 않아, 이어서 팔 때 다른 무기가 끼어들지 않는다
    List<Weapon> findAllByMemberIdAndStatusOrderByIdAsc(Long memberId, WeaponStatus status);

    // 다음 대표 무기 고르기: 전투력 높은 순, 같으면 먼저 만든 순
    List<Weapon> findAllByMemberIdAndStatusOrderByPowerDescIdAsc(Long memberId, WeaponStatus status);

    // 추억의 서고: 최근에 부서지거나 각성한 순
    List<Weapon> findAllByMemberIdAndStatusNotOrderByUpdatedAtDesc(Long memberId, WeaponStatus status);

    long countByMemberIdAndStatus(Long memberId, WeaponStatus status);
}
