package grep.teum.domain.block.repository;

import grep.teum.domain.block.entity.MemberBlock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MemberBlockRepository extends JpaRepository<MemberBlock, Long> {

    // 새로 저장하면 1, 이미 있으면 0. 같은 차단이 동시에 들어와도 unique 키 에러 없이 한 줄만 남는다
    @Modifying
    @Query(value = """
            insert ignore into member_block (blocker_id, blocked_id, created_at, updated_at)
            values (:blockerId, :blockedId, :now, :now)""", nativeQuery = true)
    int createIfAbsent(Long blockerId, Long blockedId, LocalDateTime now);

    @Modifying
    @Query("delete from MemberBlock b where b.blockerId = :blockerId and b.blockedId = :blockedId")
    void deleteByBlockerIdAndBlockedId(Long blockerId, Long blockedId);

    boolean existsByBlockerIdAndBlockedId(Long blockerId, Long blockedId);

    List<MemberBlock> findAllByBlockerIdOrderByIdDesc(Long blockerId);
}
