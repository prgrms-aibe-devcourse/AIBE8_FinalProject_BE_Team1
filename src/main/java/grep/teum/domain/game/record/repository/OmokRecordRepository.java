package grep.teum.domain.game.record.repository;

import grep.teum.domain.game.record.dto.response.FriendOmokRecordResponse;
import grep.teum.domain.game.record.entity.OmokRecord;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OmokRecordRepository extends JpaRepository<OmokRecord, Long> {

    // 최근 5판. 친구 대국은 뺀다
    @Query("""
            SELECT r FROM OmokRecord r
            WHERE r.friendGame = false AND (r.blackMemberId = :memberId OR r.whiteMemberId = :memberId)
            ORDER BY r.id DESC
            LIMIT 5
            """)
    List<OmokRecord> findRecent(Long memberId);

    // 친구 대국을 상대마다 모은 승·패·무
    @Query("""
            SELECT new grep.teum.domain.game.record.dto.response.FriendOmokRecordResponse(
                CASE WHEN r.blackMemberId = :memberId THEN r.whiteMemberId ELSE r.blackMemberId END,
                SUM(CASE WHEN (r.blackMemberId = :memberId AND r.status = GameStatus.BLACK_WIN)
                    OR (r.whiteMemberId = :memberId AND r.status = GameStatus.WHITE_WIN) THEN 1L ELSE 0L END),
                SUM(CASE WHEN (r.blackMemberId = :memberId AND r.status = GameStatus.WHITE_WIN)
                    OR (r.whiteMemberId = :memberId AND r.status = GameStatus.BLACK_WIN) THEN 1L ELSE 0L END),
                SUM(CASE WHEN r.status = GameStatus.DRAW THEN 1L ELSE 0L END))
            FROM OmokRecord r
            WHERE r.friendGame = true AND (r.blackMemberId = :memberId OR r.whiteMemberId = :memberId)
            GROUP BY CASE WHEN r.blackMemberId = :memberId THEN r.whiteMemberId ELSE r.blackMemberId END
            """)
    List<FriendOmokRecordResponse> findFriendRecords(Long memberId);
}
