package grep.teum.domain.report.repository;

import grep.teum.domain.report.dto.CountPerMember;
import grep.teum.domain.report.entity.Sanction;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SanctionRepository extends JpaRepository<Sanction, Long> {

    long countByMemberId(Long memberId);

    Optional<Sanction> findFirstByMemberIdOrderByIdDesc(Long memberId);

    @Query("""
            select new grep.teum.domain.report.dto.CountPerMember(s.memberId, count(s)) from Sanction s
            where s.memberId in :memberIds
            group by s.memberId""")
    List<CountPerMember> countByMemberIds(Collection<Long> memberIds);

    @Modifying
    @Query("delete from Sanction s where s.memberId in :memberIds")
    void deleteAllByMemberIdIn(Collection<Long> memberIds);
}
