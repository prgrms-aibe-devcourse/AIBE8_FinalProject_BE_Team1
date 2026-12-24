package grep.teum.domain.game.forge.enums;

/**
 * 결투 결과. 결투 기록에는 신청한 사람 입장으로 남긴다.
 */
public enum DuelResult {
    WIN,
    DRAW,
    LOSE;

    // 상대 입장의 결과
    public DuelResult opposite() {
        return switch (this) {
            case WIN -> LOSE;
            case DRAW -> DRAW;
            case LOSE -> WIN;
        };
    }
}
