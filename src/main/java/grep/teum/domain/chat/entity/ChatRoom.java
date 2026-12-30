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
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_chat_room_low_high",
                        columnNames = {"low_member_id", "high_member_id"}),
        indexes = @Index(name = "idx_chat_room_high", columnList = "high_member_id"))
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
}
