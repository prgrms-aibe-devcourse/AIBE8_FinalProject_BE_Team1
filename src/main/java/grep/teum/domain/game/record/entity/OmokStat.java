package grep.teum.domain.game.record.entity;

import grep.teum.domain.game.record.enums.GameResult;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 한 회원의 오목 전적(승·패·무). 랭킹을 매번 기록 전체에서 세지 않으려고 판이 끝날 때마다 OmokRecord와 같이 올린다.
 *
 * <p>winReachedAt은 지금 승 수에 오른 시각이다. 승 수·승률이 같으면 먼저 오른 사람이 랭킹에서 위다. 이긴 적이 없으면 null.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_omok_stat_member", columnNames = "member_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OmokStat extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "win_count", nullable = false)
    private int winCount;

    @Column(name = "lose_count", nullable = false)
    private int loseCount;

    @Column(name = "draw_count", nullable = false)
    private int drawCount;

    @Column(name = "win_reached_at")
    private LocalDateTime winReachedAt;

    // 판이 끝난 시각(endedAt)에 그 결과를 하나 더한다
    public void add(GameResult result, LocalDateTime endedAt) {
        switch (result) {
            case WIN -> {
                winCount++;
                winReachedAt = endedAt;
            }
            case LOSS -> loseCount++;
            case DRAW -> drawCount++;
        }
    }
}
