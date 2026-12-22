package grep.teum.domain.game.record.repository;

import grep.teum.domain.game.record.entity.OmokRecord;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OmokRecordRepository extends JpaRepository<OmokRecord, Long> {

    List<OmokRecord> findTop5ByBlackMemberIdOrWhiteMemberIdOrderByIdDesc(Long blackMemberId, Long whiteMemberId);
}
