package grep.teum.domain.chat.entity;

import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        uniqueConstraints = @UniqueConstraint(name = "uk_chat_room_friendship", columnNames = "friendship_id"),
        indexes = {
            @Index(name = "idx_chat_room_low_high", columnList = "low_member_id, high_member_id"),
            @Index(name = "idx_chat_room_high", columnList = "high_member_id")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatRoom extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "low_member_id", nullable = false)
    private Long lowMemberId;

    @Column(name = "high_member_id", nullable = false)
    private Long highMemberId;

    @Column(name = "low_last_read_message_id", nullable = false)
    private Long lowLastReadMessageId;

    @Column(name = "high_last_read_message_id", nullable = false)
    private Long highLastReadMessageId;

    @Column(name = "low_left_message_id", nullable = false)
    private Long lowLeftMessageId;

    @Column(name = "high_left_message_id", nullable = false)
    private Long highLeftMessageId;

    // 대화방을 만들 때의 friend.id. 다시 친구가 되면 번호가 바뀌어서 새 대화방을 만든다
    @Column(name = "friendship_id")
    private Long friendshipId;

    public ChatRoom(Long friendshipId, Long memberId, Long otherMemberId) {
        this.friendshipId = friendshipId;
        this.lowMemberId = Math.min(memberId, otherMemberId);
        this.highMemberId = Math.max(memberId, otherMemberId);
        this.lowLastReadMessageId = 0L;
        this.highLastReadMessageId = 0L;
        this.lowLeftMessageId = 0L;
        this.highLeftMessageId = 0L;
    }

    public boolean hasMember(Long memberId) {
        return memberId.equals(lowMemberId) || memberId.equals(highMemberId);
    }

    public Long getOtherMemberId(Long memberId) {
        return memberId.equals(lowMemberId) ? highMemberId : lowMemberId;
    }

    // 보이지 않게 된 메시지를 안 읽은 것으로 세지 않도록 읽은 위치도 함께 옮긴다
    public void leave(Long memberId, Long lastMessageId) {
        if (memberId.equals(lowMemberId)) {
            lowLeftMessageId = lastMessageId;
            lowLastReadMessageId = lastMessageId;
        } else {
            highLeftMessageId = lastMessageId;
            highLastReadMessageId = lastMessageId;
        }
    }

    public Long getLeftMessageId(Long memberId) {
        return memberId.equals(lowMemberId) ? lowLeftMessageId : highLeftMessageId;
    }

    // 나가기 전에 온 메시지는 보이지 않는다
    public boolean canSee(Long memberId, Long messageId) {
        return hasMember(memberId) && messageId > getLeftMessageId(memberId);
    }
}
