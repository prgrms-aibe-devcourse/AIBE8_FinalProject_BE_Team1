package grep.teum.domain.game.arcade.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 혼자 하는 미니게임. 지뢰찾기는 난이도마다 기록을 따로 둔다.
 *
 * <p>maxScore는 한 판에서 낼 수 있는 가장 높은 점수다. 퀴즈는 문제 수, 지뢰찾기는 지뢰가 없는 칸 수(가로 × 세로 - 지뢰)라서
 * 점수가 maxScore면 다 맞혔거나 지뢰찾기를 깬 판이다. 문제 수와 판 크기는 프론트 게임 화면과 같아야 한다.
 */
@Getter
@RequiredArgsConstructor
public enum ArcadeGame {
    HTTP_STATUS(10),
    PORT(10),
    MINESWEEPER_BEGINNER(9 * 9 - 10),
    MINESWEEPER_INTERMEDIATE(16 * 16 - 40),
    MINESWEEPER_EXPERT(30 * 16 - 99);

    private final int maxScore;

    public boolean isValidScore(int score) {
        return score >= 0 && score <= maxScore;
    }
}
