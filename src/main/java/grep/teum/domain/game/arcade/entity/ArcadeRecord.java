package grep.teum.domain.game.arcade.entity;

import grep.teum.domain.game.arcade.enums.ArcadeGame;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 한 회원의 미니게임 한 종류 기록: 끝낸 판 수와 최고 기록.
 *
 * <p>점수가 높은 판이 더 좋은 기록이고, 점수가 같으면 더 빨리 끝낸 판이 더 좋다. 그래서 지뢰찾기는 깬 판 중 가장 빠른 판이,
 * 아직 깬 적이 없으면 칸을 가장 많이 연 판이 최고 기록이다. 끝낸 판이 없으면 최고 기록 값은 모두 null이다.
 */
@Entity
@Table(
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_arcade_record_member_game",
                        columnNames = {"member_id", "game"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ArcadeRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ArcadeGame game;

    @Column(nullable = false)
    private int playCount;

    private Integer bestScore;

    private Long bestElapsedMs;

    private LocalDateTime bestPlayedAt;

    public ArcadeRecord(Long memberId, ArcadeGame game) {
        this.memberId = memberId;
        this.game = game;
    }

    // 끝낸 판 하나를 더하고, 최고 기록보다 좋으면 바꾼다. 최고 기록이 바뀌었는지 돌려준다
    public boolean addPlay(int score, long elapsedMs, LocalDateTime playedAt) {
        playCount++;
        if (!isBetterThanBest(score, elapsedMs)) {
            return false;
        }
        bestScore = score;
        bestElapsedMs = elapsedMs;
        bestPlayedAt = playedAt;
        return true;
    }

    private boolean isBetterThanBest(int score, long elapsedMs) {
        if (bestScore == null) {
            return true;
        }
        if (score != bestScore) {
            return score > bestScore;
        }
        return elapsedMs < bestElapsedMs;
    }
}
