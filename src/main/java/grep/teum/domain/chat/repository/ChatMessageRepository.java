package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.entity.ChatMessage;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findAllByIdLessThanOrderByIdDesc(Long id, Limit limit);

    long countByMemberIdAndCreatedAtAfter(Long memberId, LocalDateTime createdAt);

    @Modifying
    @Query("delete from ChatMessage m where m.createdAt < :cutoff")
    int deleteAllCreatedBefore(LocalDateTime cutoff);
}
