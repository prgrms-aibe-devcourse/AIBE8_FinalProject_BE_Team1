package grep.teum.domain.game.arcade.repository;

import grep.teum.domain.game.arcade.entity.ArcadeRecord;
import grep.teum.domain.game.arcade.enums.ArcadeGame;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ArcadeRecordRepository extends JpaRepository<ArcadeRecord, Long> {

    List<ArcadeRecord> findAllByMemberId(Long memberId);

    boolean existsByMemberIdAndGame(Long memberId, ArcadeGame game);

    // 같은 게임 판이 동시에 두 개 끝나도(탭 두 개) 판 수를 빠짐없이 더하고 최고 기록을 바르게 고르도록 잠그고 읽는다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ArcadeRecord r where r.memberId = :memberId and r.game = :game")
    Optional<ArcadeRecord> findByMemberIdAndGameForUpdate(Long memberId, ArcadeGame game);
}
