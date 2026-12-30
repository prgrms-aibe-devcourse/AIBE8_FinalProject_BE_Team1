package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.entity.ChatSanction;
import grep.teum.domain.report.enums.ReportTargetType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChatSanctionRepository extends JpaRepository<ChatSanction, Long> {

    List<ChatSanction> findAllByMemberIdOrderByCreatedAtAscIdAsc(Long memberId);

    @Modifying
    @Query("delete from ChatSanction s where s.targetType = :targetType and s.targetId = :targetId")
    void deleteByTarget(ReportTargetType targetType, Long targetId);

    @Modifying
    @Query("delete from ChatSanction s where s.memberId in :memberIds")
    void deleteAllByMemberIdIn(Collection<Long> memberIds);
}
