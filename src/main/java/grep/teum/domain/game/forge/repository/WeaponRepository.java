package grep.teum.domain.game.forge.repository;

import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.WeaponStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeaponRepository extends JpaRepository<Weapon, Long> {

    // 부서지거나 각성한 무기도 센다 (행을 지우지 않고 추억의 서고에 남긴다)
    boolean existsByMemberId(Long memberId);

    // 무기고: 전투력 높은 순, 같으면 먼저 만든 순
    List<Weapon> findAllByMemberIdAndStatusOrderByPowerDescIdAsc(Long memberId, WeaponStatus status);

    // 추억의 서고: 최근에 부서지거나 각성한 순
    List<Weapon> findAllByMemberIdAndStatusNotOrderByUpdatedAtDesc(Long memberId, WeaponStatus status);

    long countByMemberIdAndStatus(Long memberId, WeaponStatus status);
}
