package grep.teum.domain.game.record.entity;

import grep.teum.domain.game.record.enums.GameResult;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 한 회원의 오목 전적(승·패·무)과 점수·연승. 랭킹을 매번 기록 전체에서 세지 않으려고 판이 끝날 때마다 OmokRecord와 같이 올린다.
 *
 * <p>점수는 {@link #START_SCORE}에서 시작해 이기면 {@link #WIN_SCORE}만큼 오르고, 지면 {@link #LOSS_SCORE}만큼 내려간다(0 밑으로는
 * 내려가지 않는다). 무승부는 그대로다. 기권·시간 초과·연결 끊김도 같은 패배다.
 *
 * <p>winStreak은 지금 연승이다. 지면 0으로 돌아가고 무승부는 끊지 않는다. bestWinStreak은 지금까지 가장 긴 연승이다.
 *
 * <p>winReachedAt은 지금 승 수에 오른 시각이다. 점수·승 수·승률이 같으면 먼저 오른 사람이 랭킹에서 위다. 이긴 적이 없으면 null.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_omok_stat_member", columnNames = "member_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OmokStat extends BaseEntity {

    // 처음 점수. 마이그레이션의 기본값(V20261222_1930)과 같다
    public static final int START_SCORE = 1000;
    public static final int WIN_SCORE = 20;
    public static final int LOSS_SCORE = 15;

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

    @Column(nullable = false)
    private int score = START_SCORE;

    @Column(name = "win_streak", nullable = false)
    private int winStreak;

    @Column(name = "best_win_streak", nullable = false)
    private int bestWinStreak;

    // 판이 끝난 시각(endedAt)에 그 결과를 하나 더한다
    public void add(GameResult result, LocalDateTime endedAt) {
        switch (result) {
            case WIN -> {
                winCount++;
                winReachedAt = endedAt;
                score += WIN_SCORE;
                winStreak++;
                bestWinStreak = Math.max(bestWinStreak, winStreak);
            }
            case LOSS -> {
                loseCount++;
                score = Math.max(0, score - LOSS_SCORE);
                winStreak = 0;
            }
            case DRAW -> drawCount++;
        }
    }
}
