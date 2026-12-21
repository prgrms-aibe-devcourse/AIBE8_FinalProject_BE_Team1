package grep.teum.domain.game.omok.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.dto.Position;
import grep.teum.domain.game.omok.dto.response.OmokGameResponse;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.domain.game.omok.mapper.OmokMapper;
import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.omok.repository.OmokMatchRepository;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class OmokBattleServiceTest {

    private final OmokGameRepository omokGameRepository = new OmokGameRepository();
    private final OmokMatchService omokMatchService =
            new OmokMatchService(omokGameRepository, new OmokMatchRepository());
    private final GameRecordService gameRecordService = mock(GameRecordService.class);
    private final OmokBattleService omokBattleService =
            new OmokBattleService(omokGameRepository, new OmokMapper(), gameRecordService);

    // 7번(흑)과 12번(백)이 매칭된 판에서 시작한다
    @BeforeEach
    void setUp() {
        omokMatchService.match(7L);
        omokMatchService.match(12L);
    }

    // 흑은 7행, 백은 0행에 번갈아 둬서 흑이 다섯 개를 잇는다
    private OmokBoardResult blackWins() {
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
        OmokGameResponse game = omokBattleService.move(7L, 7, 7).game();

        assertThat(game.board()[7][7]).isEqualTo(Stone.BLACK);
        assertThat(game.turn()).isEqualTo(Stone.WHITE);
    }

    @Test
    void 돌을_두면_지금_시각부터_30초가_다음_마감이다() {
        Instant before = Instant.now();

        OmokGameResponse game = omokBattleService.move(7L, 7, 7).game();

        Instant after = Instant.now();
        assertThat(game.deadline()).isBetween(before.plus(OmokGame.TURN_TIME), after.plus(OmokGame.TURN_TIME));
    }

    @Test
    void 마감이_지났어도_시간_초과로_처리되기_전이면_둘_수_있다() {
        // 60초 전에 만든 판: 흑의 마감(30초 전)이 지났지만 감시자가 아직 보지 않았다
        OmokGame late = new OmokGame("late", 30L, 31L, Instant.now().minusSeconds(60));
        omokGameRepository.save(late);
        omokGameRepository.saveGameIdByMember(30L, "late");
        omokGameRepository.saveGameIdByMember(31L, "late");
        Instant before = Instant.now();

        OmokGameResponse game = omokBattleService.move(30L, 7, 7).game();

        assertThat(game.board()[7][7]).isEqualTo(Stone.BLACK);
        assertThat(game.deadline()).isAfterOrEqualTo(before.plus(OmokGame.TURN_TIME));
    }

    @Test
    void 다섯_개를_이으면_이기고_두_회원의_대국_중_기록이_지워진다() {
        OmokGameResponse game = blackWins().game();

        assertThat(game.status()).isEqualTo(GameStatus.BLACK_WIN);
        // 화면이 이긴 다섯 돌에 테두리를 그린다 (7행 0~4열)
        assertThat(game.winLine())
                .containsExactlyInAnyOrder(
                        new Position(7, 0),
                        new Position(7, 1),
                        new Position(7, 2),
                        new Position(7, 3),
                        new Position(7, 4));
        assertThat(omokGameRepository.findGameIdByMemberId(7L)).isEmpty();
        assertThat(omokGameRepository.findGameIdByMemberId(12L)).isEmpty();
    }

    @Test
    void 다시_매칭된_새_판은_판_버전을_처음부터_센다() {
        OmokBoardResult ended = blackWins();
        assertThat(ended.game().version()).isEqualTo(9);

        omokMatchService.match(7L);
        omokMatchService.match(12L);
        OmokGameResponse next = omokBattleService.move(7L, 7, 7).game();

        assertThat(next.id()).isNotEqualTo(ended.game().id());
        assertThat(next.version()).isEqualTo(1);
    }

    @Test
    void 기권하면_상대가_이기고_두_회원의_대국_중_기록이_지워진다() {
        OmokGameResponse game = omokBattleService.resign(7L).game();

        assertThat(game.status()).isEqualTo(GameStatus.WHITE_WIN);
        assertThat(game.resigned()).isTrue();
        assertThat(game.deadline()).isNull();
        assertThat(omokGameRepository.findGameIdByMemberId(7L)).isEmpty();
        assertThat(omokGameRepository.findGameIdByMemberId(12L)).isEmpty();
    }

    @Test
    void 대국_중이_아니면_기권할_수_없다() {
        assertError(() -> omokBattleService.resign(20L), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
    }

    // ===== 전적: 끝난 판만 한 번 남긴다 (#271) =====

    @Test
    void 두는_중에는_전적에_남기지_않는다() {
        omokBattleService.move(7L, 7, 7);
        omokBattleService.requestUndo(7L);
        omokBattleService.rejectUndo(12L);

        verify(gameRecordService, never()).save(any());
    }

    @Test
    void 다섯_개를_이어_끝나면_끝난_판을_전적에_한_번_남긴다() {
        blackWins();

        ArgumentCaptor<OmokGame> saved = ArgumentCaptor.forClass(OmokGame.class);
        verify(gameRecordService, times(1)).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(GameStatus.BLACK_WIN);
    }

    @Test
    void 기권으로_끝난_뒤_또_기권해도_전적은_한_번만_남는다() {
        omokBattleService.resign(7L);
        assertError(() -> omokBattleService.resign(12L), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);

        verify(gameRecordService, times(1)).save(any());
    }

    @Test
    void 시간_초과로_끝나도_전적에_남긴다() {
        OmokGame game = playingGame();
        for (int i = 0; i < 2; i++) {
            omokBattleService.timeOutExpiredGames(afterDeadline(game));
            omokBattleService.move(12L, 0, i);
        }
        Instant later = afterDeadline(game).plusSeconds(3600);
        omokBattleService.timeOutExpiredGames(afterDeadline(game));
        // 끝난 뒤 스케줄러가 또 돌아도 다시 남기지 않는다
        omokBattleService.timeOutExpiredGames(later);

        verify(gameRecordService, times(1)).save(game);
    }

    @Test
    void 기권으로_끝난_뒤_또_기권하면_대국_중이_아니다() {
        omokBattleService.resign(7L);

        assertError(() -> omokBattleService.resign(12L), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
    }

    @Test
    void 무르기를_요청하고_상대가_수락하면_수가_빠지고_요청한_사람_차례다() {
        omokBattleService.move(7L, 7, 7);

        OmokGameResponse requested = omokBattleService.requestUndo(7L).game();
        OmokGameResponse accepted = omokBattleService.acceptUndo(12L).game();

        assertThat(requested.undoRequestedBy()).isEqualTo(Stone.BLACK);
        assertThat(accepted.moves()).isEmpty();
        assertThat(accepted.turn()).isEqualTo(Stone.BLACK);
        assertThat(accepted.undoRequestedBy()).isNull();
    }

    @Test
    void 무르기를_거절하면_판은_그대로다() {
        omokBattleService.move(7L, 7, 7);
        omokBattleService.requestUndo(7L);

        OmokGameResponse rejected = omokBattleService.rejectUndo(12L).game();

        assertThat(rejected.moves()).hasSize(1);
        assertThat(rejected.undoRequestedBy()).isNull();
    }

    @Test
    void 대국_중이_아니면_무르기를_주고받을_수_없다() {
        assertError(() -> omokBattleService.requestUndo(20L), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
        assertError(() -> omokBattleService.acceptUndo(20L), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
        assertError(() -> omokBattleService.rejectUndo(20L), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
    }

    @Test
    void 판이_끝나면_두_회원_모두_다시_매칭할_수_있다() {
        blackWins();

        omokMatchService.match(7L);

        assertThat(omokMatchService.match(12L)).isPresent();
    }

    // 매칭된 판의 마감이 지난 시각
    private Instant afterDeadline(OmokGame game) {
        return game.getDeadline().plusSeconds(1);
    }

    private OmokGame playingGame() {
        String gameId = omokGameRepository.findGameIdByMemberId(7L).orElseThrow();
        return omokGameRepository.findById(gameId).orElseThrow();
    }

    @Test
    void 마감이_남은_판은_바뀌지_않는다() {
        assertThat(omokBattleService.timeOutExpiredGames(Instant.now())).isEmpty();
    }

    @Test
    void 마감이_지난_판은_차례가_넘어가고_바뀐_판으로_돌려준다() {
        OmokGame game = playingGame();

        List<OmokBoardResult> changed = omokBattleService.timeOutExpiredGames(afterDeadline(game));

        assertThat(changed).singleElement().satisfies(result -> {
            assertThat(result.game().id()).isEqualTo(game.getId());
            assertThat(result.game().turn()).isEqualTo(Stone.WHITE);
            assertThat(result.blackMemberId()).isEqualTo(7L);
            assertThat(result.whiteMemberId()).isEqualTo(12L);
        });
    }

    @Test
    void 끝난_판은_건드리지_않는다() {
        OmokGame game = playingGame();
        Instant later = afterDeadline(game).plusSeconds(3600);
        blackWins();

        assertThat(omokBattleService.timeOutExpiredGames(later)).isEmpty();
    }

    @Test
    void 같은_사람이_3번_연속_넘겨_끝나면_두_회원의_대국_중_기록이_지워진다() {
        OmokGame game = playingGame();

        // 흑 넘김 → 백 둠, 두 번 되풀이한 뒤 흑이 한 번 더 넘긴다
        for (int i = 0; i < 2; i++) {
            omokBattleService.timeOutExpiredGames(afterDeadline(game));
            omokBattleService.move(12L, 0, i);
        }
        omokBattleService.timeOutExpiredGames(afterDeadline(game));

        assertThat(game.getStatus()).isEqualTo(GameStatus.WHITE_WIN);
        assertThat(game.isTimedOut()).isTrue();
        assertThat(omokGameRepository.findGameIdByMemberId(7L)).isEmpty();
        assertThat(omokGameRepository.findGameIdByMemberId(12L)).isEmpty();
    }
}
