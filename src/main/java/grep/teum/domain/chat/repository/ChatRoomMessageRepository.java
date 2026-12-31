package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.entity.ChatRoomMessage;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChatRoomMessageRepository extends JpaRepository<ChatRoomMessage, Long> {

    List<ChatRoomMessage> findAllByChatRoomIdAndIdGreaterThanAndIdLessThanOrderByIdDesc(
            Long chatRoomId, Long afterId, Long beforeId, Limit limit);

    @Query("""
            select m from ChatRoomMessage m
            where m.id in (
                select max(l.id) from ChatRoomMessage l where l.chatRoom.id in :chatRoomIds group by l.chatRoom.id)""")
    List<ChatRoomMessage> findLastMessages(Collection<Long> chatRoomIds);

    @Query("select m.chatRoom.id from ChatRoomMessage m where m.id = :messageId")
    Optional<Long> findChatRoomIdById(Long messageId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from ChatRoomMessage m where m.id = :messageId")
    Optional<ChatRoomMessage> findByIdForUpdate(Long messageId);

    @Query("""
            select count(m) > 0 from ChatRoomMessage m
            where m.chatRoom.id = :chatRoomId
            and exists (
                select 1 from Report p
                where p.targetType = CHAT_ROOM_MESSAGE and p.targetId = m.id and p.status = PENDING)""")
    boolean existsPendingReport(Long chatRoomId);

    @Modifying
    @Query("delete from ChatRoomMessage m where m.chatRoom.id = :chatRoomId and m.id <= :messageId")
    void deleteAllUpTo(Long chatRoomId, Long messageId);

    List<ChatRoomMessage> findAllByChatRoomIdAndIdGreaterThanOrderByIdAsc(Long chatRoomId, Long afterId, Limit limit);

    @Query("select max(m.id) from ChatRoomMessage m where m.chatRoom.id = :chatRoomId and m.id <= :messageId")
    Optional<Long> findLastIdUpTo(Long chatRoomId, Long messageId);

    @Modifying
    @Query("delete from ChatRoomMessage m where m.chatRoom.id in :chatRoomIds")
    void deleteAllByChatRoomIds(Collection<Long> chatRoomIds);

    // sender_id에는 인덱스가 없어서 대화방으로 먼저 좁힌다. 관리자가 검토하지 않은 신고가 있는 메시지는 남긴다
    @Modifying
    @Query("""
            delete from ChatRoomMessage m
            where m.chatRoom.id in :chatRoomIds and m.senderId in :senderIds
            and not exists (
                select 1 from Report p
                where p.targetType = CHAT_ROOM_MESSAGE and p.targetId = m.id and p.status = PENDING)""")
    void deleteAllByChatRoomIdsAndSenderIds(Collection<Long> chatRoomIds, Collection<Long> senderIds);
}
