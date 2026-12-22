package grep.teum.domain.game.forge.repository;

import grep.teum.domain.game.forge.entity.Discovery;
import grep.teum.domain.game.forge.enums.WeaponKind;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DiscoveryRepository extends JpaRepository<Discovery, Long> {

    boolean existsByMemberIdAndKindAndTier(Long memberId, WeaponKind kind, int tier);
}
