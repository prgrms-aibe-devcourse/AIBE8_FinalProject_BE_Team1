package grep.teum.domain.report.repository;

import grep.teum.domain.report.entity.Report;
import grep.teum.domain.report.enums.ReportStatus;
import grep.teum.domain.report.enums.ReportTargetType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndTargetTypeAndTargetId(Long reporterId, ReportTargetType targetType, Long targetId);

    long countByTargetTypeAndTargetIdAndStatus(ReportTargetType targetType, Long targetId, ReportStatus status);

    // 같은 대상에 들어온 신고 가운데 첫 번째만 가져온다. 나중에 내용을 고쳐도 처음 신고한 내용을 보여 준다
    @Query("""
            select r from Report r
            where r.id > :afterId
            and r.id in (
                select min(p.id) from Report p
                where p.status = PENDING
                group by p.targetType, p.targetId)
            order by r.id""")
    List<Report> findFirstPendingPerTarget(long afterId, Limit limit);

    List<Report> findAllByStatusAndTargetIdIn(ReportStatus status, Collection<Long> targetIds);

    // 이 대상의 처리하지 않은 신고를 한꺼번에 처리한다. 다른 관리자가 먼저 처리했으면 0을 돌려준다
    @Modifying
    @Query("""
            update Report r set r.status = :status, r.updatedAt = :now
            where r.targetType = :targetType and r.targetId = :targetId and r.status = PENDING""")
    int handlePending(ReportTargetType targetType, Long targetId, ReportStatus status, LocalDateTime now);

    @Modifying
    @Query("""
            delete from Report r
            where r.reportedMemberId in :memberIds
            and not (r.targetType = CHAT_ROOM_MESSAGE and r.status = PENDING)""")
    void deleteAllByReportedMemberIdIn(Collection<Long> memberIds);
}
