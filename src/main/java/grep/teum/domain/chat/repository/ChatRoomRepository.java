package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.entity.ChatRoom;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
