package grep.teum.domain.game.record.repository;

import grep.teum.domain.game.record.dto.GameRecordCount;
import grep.teum.domain.game.record.entity.GameRecord;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GameRecordRepository extends JpaRepository<GameRecord, Long> {

    // 흑으로 이긴 판 + 백으로 이긴 판을 승, 반대를 패로 센다. 둔 판이 없으면 모두 0
    @Query("""
            select new grep.teum.domain.game.record.dto.GameRecordCount(
                coalesce(sum(case when (r.blackMemberId = :memberId and r.status = grep.teum.domain.game.omok.enums.GameStatus.BLACK_WIN)
                                    or (r.whiteMemberId = :memberId and r.status = grep.teum.domain.game.omok.enums.GameStatus.WHITE_WIN)
                                  then 1 else 0 end), 0),
                coalesce(sum(case when (r.blackMemberId = :memberId and r.status = grep.teum.domain.game.omok.enums.GameStatus.WHITE_WIN)
                                    or (r.whiteMemberId = :memberId and r.status = grep.teum.domain.game.omok.enums.GameStatus.BLACK_WIN)
                                  then 1 else 0 end), 0),
                coalesce(sum(case when r.status = grep.teum.domain.game.omok.enums.GameStatus.DRAW then 1 else 0 end), 0))
            from GameRecord r
            where r.blackMemberId = :memberId or r.whiteMemberId = :memberId
            """)
    GameRecordCount countByMemberId(Long memberId);

    List<GameRecord> findTop5ByBlackMemberIdOrWhiteMemberIdOrderByIdDesc(Long blackMemberId, Long whiteMemberId);
}
