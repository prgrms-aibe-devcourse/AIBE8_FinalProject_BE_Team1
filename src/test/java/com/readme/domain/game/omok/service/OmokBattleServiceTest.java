package com.readme.domain.game.omok.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.game.omok.enums.GameStatus;
import com.readme.domain.game.omok.enums.Stone;
import com.readme.domain.game.omok.repository.OmokGameRepository;
import com.readme.domain.game.omok.repository.OmokMatchRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OmokBattleServiceTest {

    private final OmokGameRepository omokGameRepository = new OmokGameRepository();
    private final OmokMatchService omokMatchService =
            new OmokMatchService(omokGameRepository, new OmokMatchRepository());
    private final OmokBattleService omokBattleService = new OmokBattleService(omokGameRepository);

    // 7번(흑)과 12번(백)이 매칭된 판에서 시작한다
    @BeforeEach
    void setUp() {
        omokMatchService.match(7L);
        omokMatchService.match(12L);
    }

    // 흑은 7행, 백은 0행에 번갈아 둬서 흑이 다섯 개를 잇는다
    private OmokGame blackWins() {
        for (int col = 0; col < 4; col++) {
            omokBattleService.move(7L, 7, col);
            omokBattleService.move(12L, 0, col);
        }
        return omokBattleService.move(7L, 7, 4);
    }

    private void assertError(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }

    // ===== 예외: 대국 중이 아님, 상대 차례, 좌표 없음 =====

    @Test
    void 매칭되지_않은_회원이_두면_예외() {
        assertError(() -> omokBattleService.move(20L, 7, 7), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
    }

    @Test
    void 백이_먼저_두면_예외() {
        assertError(() -> omokBattleService.move(12L, 7, 7), ErrorCode.OMOK_NOT_YOUR_TURN_EXCEPTION);
    }

    @Test
    void 좌표가_없으면_판_밖으로_본다() {
        assertError(() -> omokBattleService.move(7L, null, 7), ErrorCode.OMOK_OUT_OF_BOARD_EXCEPTION);
        assertError(() -> omokBattleService.move(7L, 7, null), ErrorCode.OMOK_OUT_OF_BOARD_EXCEPTION);
    }

    @Test
    void 판이_끝난_뒤에_두면_대국_중이_아니다() {
        blackWins();

        assertError(() -> omokBattleService.move(12L, 1, 1), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
    }

    // ===== 정상: 보낸 사람의 색으로 두고, 끝나면 대국 중 기록을 지운다 =====

    @Test
    void 보낸_사람의_색으로_두고_차례가_넘어간다() {
        OmokGame game = omokBattleService.move(7L, 7, 7);

        assertThat(game.getBoard().snapshot()[7][7]).isEqualTo(Stone.BLACK);
        assertThat(game.getTurn()).isEqualTo(Stone.WHITE);
    }

    @Test
    void 다섯_개를_이으면_이기고_두_회원의_대국_중_기록이_지워진다() {
        OmokGame game = blackWins();

        assertThat(game.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
        assertThat(omokGameRepository.findGameIdByMemberId(7L)).isEmpty();
        assertThat(omokGameRepository.findGameIdByMemberId(12L)).isEmpty();
    }

    @Test
    void 판이_끝나면_두_회원_모두_다시_매칭할_수_있다() {
        blackWins();

        omokMatchService.match(7L);

        assertThat(omokMatchService.match(12L)).isPresent();
    }
}
