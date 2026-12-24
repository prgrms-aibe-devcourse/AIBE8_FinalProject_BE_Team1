package grep.teum.domain.game.omok.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 한 칸에 돌을 놓았을 때 그 돌을 지나는 한 줄의 모양. 점수가 클수록 이기는 데 가깝다.
 */
@Getter
@RequiredArgsConstructor
public enum OmokPattern {
    // 정확히 5개
    FIVE(1_000_000),
    // 5를 만드는 자리가 두 곳 이상이라 한 번에 막을 수 없는 4
    OPEN_FOUR(100_000),
    // 5를 만드는 자리가 한 곳인 4
    FOUR(1_200),
    // 막지 않으면 OPEN_FOUR가 되는 3
    OPEN_THREE(1_000),
    // FOUR까지만 되는 3
    THREE(120),
    // OPEN_THREE가 될 수 있는 2
    OPEN_TWO(100),
    NONE(0);

    private final int score;
}
