package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.entity.ChatRoomMessage;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatRoomMessageRepository extends JpaRepository<ChatRoomMessage, Long> {

    List<ChatRoomMessage> findAllByChatRoomIdAndIdLessThanOrderByIdDesc(Long chatRoomId, Long id, Limit limit);
}
