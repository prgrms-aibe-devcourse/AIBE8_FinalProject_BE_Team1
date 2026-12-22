package grep.teum.domain.game.record.enums;

import java.util.Arrays;
import java.util.Comparator;

/**
 * 오목 점수로 정하는 티어(칭호). 게임처럼 보이지 않게 개발자 직급 이름을 쓴다.
 *
 * <p>저장하지 않고 점수로 그때그때 정한다. 그래서 점수가 내려가면 티어도 바로 내려간다.
 */
public enum OmokTier {
    INTERN(0),
    JUNIOR(1000),
    MID(1200),
    SENIOR(1400),
    STAFF(1600),
    PRINCIPAL(1800);

    // 이 점수부터 이 티어다
    private final int minScore;

    OmokTier(int minScore) {
        this.minScore = minScore;
    }

    // 점수가 넘은 티어 중 가장 높은 것
    public static OmokTier of(int score) {
        return Arrays.stream(values())
                .filter(tier -> score >= tier.minScore)
                .max(Comparator.comparingInt(tier -> tier.minScore))
                .orElse(INTERN);
    }
}
