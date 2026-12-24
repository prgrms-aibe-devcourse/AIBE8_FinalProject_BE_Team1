package grep.teum.domain.block.entity;

import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원 차단. 누가 누구를 막았는지 방향마다 한 줄이다. 서로 막으면 두 줄이 되고, 한 줄이라도 있으면 서로 안 보인다.
 *
 * <p>회원은 member 도메인 데이터라 id만 둔다. 저장은 MemberBlockRepository.createIfAbsent로 한다.
 */
@Entity
@Table(
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_member_block_blocker_blocked",
                        columnNames = {"blocker_id", "blocked_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberBlock extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "blocker_id", nullable = false)
    private Long blockerId;

    @Column(name = "blocked_id", nullable = false)
    private Long blockedId;
}
