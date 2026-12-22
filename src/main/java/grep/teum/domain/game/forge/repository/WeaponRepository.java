package grep.teum.domain.game.forge.repository;

import grep.teum.domain.game.forge.entity.Weapon;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeaponRepository extends JpaRepository<Weapon, Long> {

    // 부서지거나 각성한 무기도 센다 (행을 지우지 않고 추억의 서고에 남긴다)
    boolean existsByMemberId(Long memberId);
}
