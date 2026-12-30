package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.entity.ChatRoomMessage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChatRoomMessageRepository extends JpaRepository<ChatRoomMessage, Long> {

    List<ChatRoomMessage> findAllByChatRoomIdAndIdLessThanOrderByIdDesc(Long chatRoomId, Long id, Limit limit);

    @Query("select max(m.id) from ChatRoomMessage m where m.chatRoom.id = :chatRoomId and m.id <= :messageId")
    Optional<Long> findLastIdUpTo(Long chatRoomId, Long messageId);
}
