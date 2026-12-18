package com.readme.domain.game.omok.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.game.omok.dto.Position;
import com.readme.domain.game.omok.enums.GameStatus;
import com.readme.domain.game.omok.enums.Stone;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class OmokGameTest {

    private final OmokGame game = new OmokGame("test");

    @Test
    void 가로로_다섯_개를_이으면_이긴다() {
        // 흑은 7행에 가로로, 백은 0행에 아무렇게나
        for (int i = 0; i < 4; i++) {
            game.place(Stone.BLACK, 7, i);
            game.place(Stone.WHITE, 0, i);
        }
        game.place(Stone.BLACK, 7, 4);

        assertThat(game.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
        assertThat(game.getWinLine()).hasSize(5);
    }

    @Test
    void 대각선으로_다섯_개를_이어도_이긴다() {
        for (int i = 0; i < 4; i++) {
            game.place(Stone.BLACK, i, 4 - i + 5);
            game.place(Stone.WHITE, 14, i);
        }
        game.place(Stone.BLACK, 4, 5);

        assertThat(game.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
    }

    @Test
    void 가운데를_마지막에_채워도_이긴다() {
        // ●●_●● 에서 가운데를 채우는 경우: 양쪽 방향을 같이 세야 잡힌다
        int[] cols = {0, 1, 3, 4};
        for (int col : cols) {
            game.place(Stone.BLACK, 5, col);
            game.place(Stone.WHITE, 10, col);
        }
        game.place(Stone.BLACK, 5, 2);

        assertThat(game.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
    }

    @Test
    void 네_개만_이으면_계속_진행한다() {
        for (int i = 0; i < 4; i++) {
            game.place(Stone.BLACK, 7, i);
            game.place(Stone.WHITE, 0, i);
        }

        assertThat(game.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(game.getTurn()).isEqualTo(Stone.BLACK);
    }

    @Test
    void 육목은_이기지_않는다() {
        int[] cols = {0, 1, 2, 4, 5};
        for (int col : cols) {
            game.place(Stone.BLACK, 3, col);
            game.place(Stone.WHITE, 12, col * 2);
        }

        // ●●●_●● 의 가운데를 채우면 6개가 이어진다
        game.place(Stone.BLACK, 3, 3);

        assertThat(game.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(game.getWinLine()).isEmpty();
        assertThat(game.getTurn()).isEqualTo(Stone.WHITE);
    }

    @Test
    void 차례가_아니면_둘_수_없다() {
        assertThatThrownBy(() -> game.place(Stone.WHITE, 7, 7))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_NOT_YOUR_TURN_EXCEPTION);
    }

    @Test
    void 돌이_있는_자리에는_둘_수_없다() {
        game.place(Stone.BLACK, 7, 7);

        assertThatThrownBy(() -> game.place(Stone.WHITE, 7, 7))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_ALREADY_PLACED_EXCEPTION);
    }

    @Test
    void 판_밖에는_둘_수_없다() {
        assertThatThrownBy(() -> game.place(Stone.BLACK, 15, 0))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_OUT_OF_BOARD_EXCEPTION);
    }

    @Test
    void 끝난_판에는_더_둘_수_없다() {
        for (int i = 0; i < 4; i++) {
            game.place(Stone.BLACK, 7, i);
            game.place(Stone.WHITE, 0, i);
        }
        game.place(Stone.BLACK, 7, 4);

        assertThatThrownBy(() -> game.place(Stone.WHITE, 1, 1))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_GAME_OVER_EXCEPTION);
    }

    @Test
    void 무르면_돌이_빠지고_차례가_돌아온다() {
        game.place(Stone.BLACK, 7, 7);
        game.place(Stone.WHITE, 7, 8);

        game.undo();

        assertThat(game.getBoard().isEmpty(7, 8)).isTrue();
        assertThat(game.getTurn()).isEqualTo(Stone.WHITE);
        assertThat(game.getMoves()).containsExactly(new Position(7, 7));
    }

    @Test
    void 이긴_수를_무르면_다시_진행되고_같은_사람_차례다() {
        for (int i = 0; i < 4; i++) {
            game.place(Stone.BLACK, 7, i);
            game.place(Stone.WHITE, 0, i);
        }
        game.place(Stone.BLACK, 7, 4);

        game.undo();

        assertThat(game.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(game.getWinLine()).isEmpty();
        assertThat(game.getTurn()).isEqualTo(Stone.BLACK);
    }

    @Test
    void 둔_수가_없으면_무를_수_없다() {
        assertThatThrownBy(game::undo)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
    }

    @Test
    void 기권하면_상대가_이긴다() {
        game.place(Stone.BLACK, 7, 7);

        game.resign(Stone.WHITE);

        assertThat(game.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
        assertThat(game.isResigned()).isTrue();
        assertThatThrownBy(game::undo).isInstanceOf(BusinessException.class);
    }

    // ===== 대전: 회원 번호로 돌 색 찾기 (#176) =====

    @Test
    void 판의_참가자가_아니면_색을_물어도_예외() {
        OmokGame battle = new OmokGame("battle", 7L, 12L);

        assertThatThrownBy(() -> battle.stoneOf(20L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_NOT_PLAYER_EXCEPTION);
    }

    @Test
    void 혼자_두기_판은_흑백_번호가_없어서_누구든_참가자가_아니다() {
        assertThatThrownBy(() -> game.stoneOf(7L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_NOT_PLAYER_EXCEPTION);
    }

    @Test
    void 흑_회원은_흑_백_회원은_백이다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L);

        assertThat(battle.stoneOf(7L)).isEqualTo(Stone.BLACK);
        assertThat(battle.stoneOf(12L)).isEqualTo(Stone.WHITE);
    }

    @Test
    void 회원_번호가_128_이상이어도_값으로_비교한다() {
        // Long은 -128~127만 같은 객체를 재사용한다. ==로 비교했다면 여기서 실패한다
        OmokGame battle = new OmokGame("battle", Long.valueOf(1000), Long.valueOf(2000));

        assertThat(battle.stoneOf(Long.valueOf(1000))).isEqualTo(Stone.BLACK);
    }
}
