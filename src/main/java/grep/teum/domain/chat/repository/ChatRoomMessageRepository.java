package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.entity.ChatRoomMessage;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChatRoomMessageRepository extends JpaRepository<ChatRoomMessage, Long> {

    List<ChatRoomMessage> findAllByChatRoomIdAndIdGreaterThanAndIdLessThanOrderByIdDesc(
            Long chatRoomId, Long afterId, Long beforeId, Limit limit);

    @Query("select max(m.id) from ChatRoomMessage m where m.chatRoom.id = :chatRoomId and m.id <= :messageId")
    Optional<Long> findLastIdUpTo(Long chatRoomId, Long messageId);

    @Modifying
    @Query("delete from ChatRoomMessage m where m.chatRoom.id in :chatRoomIds")
    void deleteAllByChatRoomIds(Collection<Long> chatRoomIds);

    // sender_id에는 인덱스가 없어서 대화방으로 먼저 좁힌다
    @Modifying
    @Query("delete from ChatRoomMessage m where m.chatRoom.id in :chatRoomIds and m.senderId in :senderIds")
    void deleteAllByChatRoomIdsAndSenderIds(Collection<Long> chatRoomIds, Collection<Long> senderIds);
}
