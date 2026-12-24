package grep.teum.domain.game.record.entity;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.dto.response.OmokGameResponse;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.record.enums.GameResult;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 끝난 오목 대전 한 판. 최근 대국을 보여 주고, 승·패·무는 OmokStat에 함께 쌓는다. 회원은 member 도메인 데이터라 id만 둔다.
 * 판이 끝난 시각은 createdAt이다.
 */
@Entity
@Table(
        uniqueConstraints = @UniqueConstraint(name = "uk_omok_record_game_id", columnNames = "game_id"),
        indexes = {
            @Index(name = "idx_omok_record_black_member", columnList = "black_member_id"),
            @Index(name = "idx_omok_record_white_member", columnList = "white_member_id")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OmokRecord extends BaseEntity {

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

    // 친구 대국인지. 점수·전적·최근 기록에 세지 않고 상대 전적에만 쓴다
    @Column(name = "friend_game", nullable = false)
    private boolean friendGame;

    // 끝난 판에서 만든다. 두는 중인 판은 승·패·무 어디에도 세지 않으므로 받지 않는다
    public OmokRecord(OmokBoardResult result) {
        OmokGameResponse game = result.game();
        if (game.status() == GameStatus.PLAYING) {
            throw new IllegalArgumentException("끝나지 않은 판은 전적에 남기지 않는다. 판 번호 : " + game.id());
        }
        this.gameId = game.id();
        this.blackMemberId = result.blackMemberId();
        this.whiteMemberId = result.whiteMemberId();
        this.status = game.status();
        this.moveCount = game.moves().size();
        this.friendGame = result.friendGame();
    }

    public Long opponentOf(Long memberId) {
        return memberId.equals(blackMemberId) ? whiteMemberId : blackMemberId;
    }

    // 그 회원 입장에서 본 결과
    public GameResult resultOf(Long memberId) {
        if (status == GameStatus.DRAW) {
            return GameResult.DRAW;
        }
        boolean won = (status == GameStatus.BLACK_WIN && memberId.equals(blackMemberId))
                || (status == GameStatus.WHITE_WIN && memberId.equals(whiteMemberId));
        return won ? GameResult.WIN : GameResult.LOSS;
    }
}
