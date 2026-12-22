package grep.teum.domain.game.record.repository;

import grep.teum.domain.game.record.dto.OmokRankRow;
import grep.teum.domain.game.record.entity.OmokStat;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface OmokStatRepository extends JpaRepository<OmokStat, Long> {

    // 랭킹 순서: 점수 > 승 수 > 승률 > 지금 승 수에 먼저 오른 사람.
    // 점수·승 수가 같으면 둔 판이 적을수록 승률이 높아서, 나눗셈 반올림 없이 판 수로 비교한다.
    // 탈퇴한 회원(excludedIds)은 순위를 매기기 전에 빼서, 뒤 사람들의 순위가 비지 않게 한다.
    // 빈 목록은 not in (null)이 되어 모든 행이 빠지므로, 뺄 회원이 없으면(noneExcluded) 조건을 건너뛴다
    String RANKED = """
            select s.member_id as memberId, s.score as score, s.win_count as winCount, s.lose_count as loseCount,
                   s.draw_count as drawCount, s.win_streak as winStreak,
                   row_number() over (
                       order by s.score desc,
                                s.win_count desc,
                                s.win_count + s.lose_count + s.draw_count asc,
                                s.win_reached_at is null, s.win_reached_at asc,
                                s.member_id asc) as ranking
            from omok_stat s
            where :noneExcluded or s.member_id not in (:excludedIds)""";

    Optional<OmokStat> findByMemberId(Long memberId);

    // 처음 끝낸 판이면 0승 0패 0무 행을 만든다. 점수·연승은 테이블 기본값(1000점, 0연승)으로 시작한다. 두 판이 동시에 끝나도 행은 하나만 생긴다
    @Modifying
    @Query(value = """
            insert into omok_stat (member_id, win_count, lose_count, draw_count, created_at, updated_at)
            values (:memberId, 0, 0, 0, :now, :now)
            on duplicate key update member_id = member_id""", nativeQuery = true)
    void createIfAbsent(Long memberId, LocalDateTime now);

    // 같은 회원의 판이 동시에 끝나도 승·패·무를 하나씩 빠짐없이 더하도록 잠그고 읽는다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from OmokStat s where s.memberId = :memberId")
    Optional<OmokStat> findByMemberIdForUpdate(Long memberId);

    @Query(value = "select * from (" + RANKED + ") r order by r.ranking", nativeQuery = true)
    Slice<OmokRankRow> findRanking(boolean noneExcluded, Collection<Long> excludedIds, Pageable pageable);

    // 순위는 전체 랭킹에서의 순위 그대로 둔다
    @Query(
            value = "select * from (" + RANKED + ") r where r.memberId in (:memberIds) order by r.ranking",
            nativeQuery = true)
    Slice<OmokRankRow> findRankingOf(
            Collection<Long> memberIds, boolean noneExcluded, Collection<Long> excludedIds, Pageable pageable);
}
