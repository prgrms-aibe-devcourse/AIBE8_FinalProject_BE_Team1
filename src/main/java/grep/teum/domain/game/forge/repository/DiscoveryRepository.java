package grep.teum.domain.game.forge.repository;

import grep.teum.domain.game.forge.entity.Discovery;
import grep.teum.domain.game.forge.enums.WeaponKind;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DiscoveryRepository extends JpaRepository<Discovery, Long> {

    boolean existsByMemberId(Long memberId);

    boolean existsByMemberIdAndKindAndTier(Long memberId, WeaponKind kind, int tier);

    List<Discovery> findAllByMemberIdOrderByIdAsc(Long memberId);
}
