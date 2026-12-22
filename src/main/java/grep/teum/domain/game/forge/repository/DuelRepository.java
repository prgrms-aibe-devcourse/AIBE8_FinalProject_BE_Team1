package grep.teum.domain.game.forge.repository;

import grep.teum.domain.game.forge.entity.Duel;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DuelRepository extends JpaRepository<Duel, Long> {

    // 내가 신청한 결투, 최근 것부터 20판
    List<Duel> findTop20ByChallengerIdOrderByIdDesc(Long challengerId);
}
