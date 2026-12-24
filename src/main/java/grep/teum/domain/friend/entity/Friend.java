package grep.teum.domain.friend.entity;

import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 친구. 한 쌍에 한 줄이고 작은 회원 id를 항상 앞 칸에 넣는다. 그래서 둘이 서로 추가해도 unique 키가 한 줄만 남긴다.
 *
 * <p>회원은 member 도메인 데이터라 id만 둔다. 저장은 FriendRepository.createIfAbsent로 한다.
 */
@Entity
@Table(
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_friend_low_high",
                        columnNames = {"low_member_id", "high_member_id"}),
        indexes = @Index(name = "idx_friend_high", columnList = "high_member_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Friend extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "low_member_id", nullable = false)
    private Long lowMemberId;

    @Column(name = "high_member_id", nullable = false)
    private Long highMemberId;

    public Long getFriendIdOf(Long memberId) {
        return memberId.equals(lowMemberId) ? highMemberId : lowMemberId;
    }
}
