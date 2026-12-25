package grep.teum.domain.game.forge.repository;

import grep.teum.domain.game.forge.entity.Duel;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DuelRepository extends JpaRepository<Duel, Long> {

    // 신청했거나 방어한 결투, 최근 것부터 20판. 내 기록을 찾을 때는 두 칸에 같은 회원 id를 넘긴다
    List<Duel> findTop20ByChallengerIdOrDefenderIdOrderByIdDesc(Long challengerId, Long defenderId);
}
