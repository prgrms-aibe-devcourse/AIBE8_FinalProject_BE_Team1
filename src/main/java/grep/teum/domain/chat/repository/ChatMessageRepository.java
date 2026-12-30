package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.entity.ChatMessage;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findAllByIdLessThanOrderByIdDesc(Long id, Limit limit);

    long countByMemberIdAndCreatedAtAfter(Long memberId, LocalDateTime createdAt);

    // 같은 메시지의 신고 요청을 한 번에 하나씩 처리하려고 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from ChatMessage m where m.id = :messageId")
    Optional<ChatMessage> findByIdForUpdate(Long messageId);

    // 관리자가 확인하지 않은 신고가 있는 메시지는 남긴다 (POL-CHAT-15)
    @Modifying
    @Query("""
            delete from ChatMessage m
            where m.createdAt < :cutoff
            and not exists (
                select r.id from Report r
                where r.targetType = CHAT_MESSAGE and r.targetId = m.id and r.status = PENDING)""")
    int deleteAllCreatedBefore(LocalDateTime cutoff);

    @Modifying
    @Query("delete from ChatMessage m where m.id = :messageId and m.createdAt < :cutoff")
    void deleteByIdAndCreatedBefore(Long messageId, LocalDateTime cutoff);
}
