package grep.teum.domain.game.omok.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.game.omok.dto.Position;
import grep.teum.domain.game.omok.enums.Stone;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class OmokAiTest {

    private final OmokAi omokAi = new OmokAi();
    private final OmokBoard board = new OmokBoard();

    private void put(Stone stone, int row, int... cols) {
        for (int col : cols) {
            board.put(stone, row, col);
        }
    }

    @Test
    void 빈_판이면_가운데에_둔다() {
        assertThat(omokAi.chooseMove(board, Stone.WHITE)).isEqualTo(new Position(7, 7));
    }

    @Test
    void 막는_것보다_내_5를_먼저_만든다() {
        put(Stone.WHITE, 3, 3, 4, 5, 6);
        put(Stone.BLACK, 3, 2);
        put(Stone.BLACK, 9, 3, 4, 5, 6);

        assertThat(omokAi.chooseMove(board, Stone.WHITE)).isEqualTo(new Position(3, 7));
    }

    @Test
    void 상대의_5를_막는다() {
        put(Stone.BLACK, 7, 3, 4, 5, 6);
        put(Stone.WHITE, 7, 2);
        put(Stone.WHITE, 3, 9, 10);

        assertThat(omokAi.chooseMove(board, Stone.WHITE)).isEqualTo(new Position(7, 7));
    }

    @Test
    void 여섯_개가_되는_자리는_5로_치지_않는다() {
        // 백이 (7,5)에 두면 6개라 이기지 않는다. 흑의 5를 막아야 한다
        put(Stone.WHITE, 7, 2, 3, 4, 6, 7);
        put(Stone.BLACK, 7, 1, 8);
        put(Stone.BLACK, 11, 4, 5, 6, 7);
        put(Stone.WHITE, 11, 3);

        assertThat(omokAi.chooseMove(board, Stone.WHITE)).isEqualTo(new Position(11, 8));
    }

    @RepeatedTest(10)
    void 상대의_열린_3을_막는다() {
        put(Stone.BLACK, 7, 6, 7, 8);
        put(Stone.WHITE, 6, 6);
        put(Stone.WHITE, 8, 9);

        // 붙여 막거나 한 칸 띄어 막아야 열린 4가 생기지 않는다
        assertThat(omokAi.chooseMove(board, Stone.WHITE))
                .isIn(new Position(7, 4), new Position(7, 5), new Position(7, 9), new Position(7, 10));
    }

    @Test
    void 비슷하게_좋은_수가_여럿이면_매번_같은_수만_두지는_않는다() {
        board.put(Stone.BLACK, 7, 7);
        Set<Position> moves = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            moves.add(omokAi.chooseMove(board, Stone.WHITE));
        }

        assertThat(moves).hasSizeGreaterThan(1);
    }

    @Test
    void 고르는_동안_판을_바꾸지_않는다() {
        board.put(Stone.BLACK, 7, 7);
        Stone[][] before = board.snapshot();

        omokAi.chooseMove(board, Stone.WHITE);

        assertThat(board.snapshot()).isDeepEqualTo(before);
    }
}
