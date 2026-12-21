package grep.teum.domain.game.record.entity;

import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 끝난 오목 대전 한 판. 전적(승·패·무)과 최근 대국을 센다. 회원은 member 도메인 데이터라 id만 둔다.
 * 판이 끝난 시각은 createdAt이다.
 */
@Entity
@Table(
        uniqueConstraints = @UniqueConstraint(name = "uk_game_record_game_id", columnNames = "game_id"),
        indexes = {
            @Index(name = "idx_game_record_black_member", columnList = "black_member_id"),
            @Index(name = "idx_game_record_white_member", columnList = "white_member_id")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GameRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "game_id", nullable = false, length = 36)
    private String gameId;

    @Column(name = "black_member_id", nullable = false)
    private Long blackMemberId;

    @Column(name = "white_member_id", nullable = false)
    private Long whiteMemberId;

    // BLACK_WIN, WHITE_WIN, DRAW 중 하나 (끝난 판만 저장한다)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GameStatus status;

    @Column(name = "move_count", nullable = false)
    private int moveCount;

    // 끝난 판에서 만든다
    public GameRecord(OmokGame game) {
        this.gameId = game.getId();
        this.blackMemberId = game.getBlackMemberId();
        this.whiteMemberId = game.getWhiteMemberId();
        this.status = game.getStatus();
        this.moveCount = game.getMoves().size();
    }

    public Long opponentOf(Long memberId) {
        return memberId.equals(blackMemberId) ? whiteMemberId : blackMemberId;
    }

    public boolean isDraw() {
        return status == GameStatus.DRAW;
    }

    public boolean isWonBy(Long memberId) {
        return (status == GameStatus.BLACK_WIN && memberId.equals(blackMemberId))
                || (status == GameStatus.WHITE_WIN && memberId.equals(whiteMemberId));
    }
}
