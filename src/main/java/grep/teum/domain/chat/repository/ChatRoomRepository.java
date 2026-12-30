package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.dto.ChatRoomUnreadCount;
import grep.teum.domain.chat.entity.ChatRoom;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

// 두 회원 id는 어느 순서로 넘겨도 된다. 작은 id를 앞 칸에 맞추는 일은 쿼리가 한다
public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    // 둘이 동시에 첫 메시지를 보내도 unique 키 에러 없이 한 줄만 남는다
    @Modifying
    @Query(value = """
            insert ignore into chat_room (low_member_id, high_member_id, created_at, updated_at)
            values (least(:memberId, :otherMemberId), greatest(:memberId, :otherMemberId), :now, :now)""", nativeQuery = true)
    void createIfAbsent(Long memberId, Long otherMemberId, LocalDateTime now);

    @Query("""
            select r from ChatRoom r
            where r.lowMemberId = least(:memberId, :otherMemberId)
            and r.highMemberId = greatest(:memberId, :otherMemberId)""")
    Optional<ChatRoom> findBetween(Long memberId, Long otherMemberId);

    // 메시지를 저장할 때까지 상대가 나가면서 방을 지우지 못하게 한다. 보내기끼리는 서로 기다리지 않는다
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("""
            select r from ChatRoom r
            where r.lowMemberId = least(:memberId, :otherMemberId)
            and r.highMemberId = greatest(:memberId, :otherMemberId)""")
    Optional<ChatRoom> findBetweenForShare(Long memberId, Long otherMemberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r from ChatRoom r
            where r.lowMemberId = least(:memberId, :otherMemberId)
            and r.highMemberId = greatest(:memberId, :otherMemberId)""")
    Optional<ChatRoom> findBetweenForUpdate(Long memberId, Long otherMemberId);

    // 최근에 메시지가 오간 방이 먼저 온다. 나간 뒤 새 메시지가 없는 방은 빠진다
    @Query("""
            select new grep.teum.domain.chat.dto.ChatRoomUnreadCount(
                case when r.lowMemberId = :memberId then r.highMemberId else r.lowMemberId end,
                (select count(m) from ChatRoomMessage m
                 where m.chatRoom = r and m.senderId <> :memberId
                 and m.id > case when r.lowMemberId = :memberId
                            then r.lowLastReadMessageId else r.highLastReadMessageId end))
            from ChatRoom r
            where (r.lowMemberId = :memberId or r.highMemberId = :memberId)
            and exists (select 1 from ChatRoomMessage m
                        where m.chatRoom = r
                        and m.id > case when r.lowMemberId = :memberId
                                   then r.lowLeftMessageId else r.highLeftMessageId end)
            order by (select max(m.id) from ChatRoomMessage m where m.chatRoom = r) desc""")
    List<ChatRoomUnreadCount> findUnreadCounts(Long memberId);

    // greatest: 여러 창에서 보낸 읽음 요청의 순서가 바뀌어도 읽은 위치가 뒤로 돌아가지 않는다
    @Modifying
    @Query("""
            update ChatRoom r
            set r.lowLastReadMessageId = case when r.lowMemberId = :memberId
                    then greatest(r.lowLastReadMessageId, :messageId) else r.lowLastReadMessageId end,
                r.highLastReadMessageId = case when r.highMemberId = :memberId
                    then greatest(r.highLastReadMessageId, :messageId) else r.highLastReadMessageId end
            where r.id = :chatRoomId""")
    void updateLastRead(Long chatRoomId, Long memberId, Long messageId);

    @Query("select r.id from ChatRoom r where r.lowMemberId in :memberIds or r.highMemberId in :memberIds")
    List<Long> findAllIdsByMemberIds(Collection<Long> memberIds);

    // memberIds는 탈퇴한 회원들이다. 상대가 나간 뒤에 온 메시지가 없으면 볼 사람이 없는 방이다
    @Query("""
            select r.id from ChatRoom r
            where r.id in :chatRoomIds
            and not exists (select 1 from ChatRoomMessage m
                            where m.chatRoom = r
                            and m.id > case when r.lowMemberId in :memberIds
                                       then r.highLeftMessageId else r.lowLeftMessageId end)""")
    List<Long> findAllIdsWithoutVisibleMessage(Collection<Long> chatRoomIds, Collection<Long> memberIds);
}
