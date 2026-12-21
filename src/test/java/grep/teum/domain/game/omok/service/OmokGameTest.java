package grep.teum.domain.game.omok.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OmokGameTest {

    private static final Instant START = Instant.parse("2026-12-21T12:00:00Z");

    private final OmokGame game = new OmokGame("test", 7L, 12L, START);

    @Test
    void 가로로_다섯_개를_이으면_이긴다() {
        // 흑은 7행에 가로로, 백은 0행에 아무렇게나
        for (int i = 0; i < 4; i++) {
            game.place(Stone.BLACK, 7, i, START);
            game.place(Stone.WHITE, 0, i, START);
        }
        game.place(Stone.BLACK, 7, 4, START);

        assertThat(game.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
        assertThat(game.getWinLine()).hasSize(5);
    }

    @Test
    void 대각선으로_다섯_개를_이어도_이긴다() {
        for (int i = 0; i < 4; i++) {
            game.place(Stone.BLACK, i, 4 - i + 5, START);
            game.place(Stone.WHITE, 14, i, START);
        }
        game.place(Stone.BLACK, 4, 5, START);

        assertThat(game.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
    }

    @Test
    void 가운데를_마지막에_채워도_이긴다() {
        // ●●_●● 에서 가운데를 채우는 경우: 양쪽 방향을 같이 세야 잡힌다
        int[] cols = {0, 1, 3, 4};
        for (int col : cols) {
            game.place(Stone.BLACK, 5, col, START);
            game.place(Stone.WHITE, 10, col, START);
        }
        game.place(Stone.BLACK, 5, 2, START);

        assertThat(game.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
    }

    @Test
    void 네_개만_이으면_계속_진행한다() {
        for (int i = 0; i < 4; i++) {
            game.place(Stone.BLACK, 7, i, START);
            game.place(Stone.WHITE, 0, i, START);
        }

        assertThat(game.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(game.getTurn()).isEqualTo(Stone.BLACK);
    }

    @Test
    void 육목은_이기지_않는다() {
        int[] cols = {0, 1, 2, 4, 5};
        for (int col : cols) {
            game.place(Stone.BLACK, 3, col, START);
            game.place(Stone.WHITE, 12, col * 2, START);
        }

        // ●●●_●● 의 가운데를 채우면 6개가 이어진다
        game.place(Stone.BLACK, 3, 3, START);

        assertThat(game.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(game.getWinLine()).isEmpty();
        assertThat(game.getTurn()).isEqualTo(Stone.WHITE);
    }

    @Test
    void 차례가_아니면_둘_수_없다() {
        assertThatThrownBy(() -> game.place(Stone.WHITE, 7, 7, START))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_NOT_YOUR_TURN_EXCEPTION);
    }

    @Test
    void 돌이_있는_자리에는_둘_수_없다() {
        game.place(Stone.BLACK, 7, 7, START);

        assertThatThrownBy(() -> game.place(Stone.WHITE, 7, 7, START))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_ALREADY_PLACED_EXCEPTION);
    }

    @Test
    void 판_밖에는_둘_수_없다() {
        assertThatThrownBy(() -> game.place(Stone.BLACK, 15, 0, START))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_OUT_OF_BOARD_EXCEPTION);
    }

    @Test
    void 끝난_판에는_더_둘_수_없다() {
        for (int i = 0; i < 4; i++) {
            game.place(Stone.BLACK, 7, i, START);
            game.place(Stone.WHITE, 0, i, START);
        }
        game.place(Stone.BLACK, 7, 4, START);

        assertThatThrownBy(() -> game.place(Stone.WHITE, 1, 1, START))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
    }

    // ===== 대전: 회원 번호로 돌 색 찾기 (#176) =====

    @Test
    void 판의_참가자가_아니면_색을_물어도_예외() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        assertThatThrownBy(() -> battle.stoneOf(20L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_NOT_PLAYER_EXCEPTION);
    }

    @Test
    void 흑_회원은_흑_백_회원은_백이다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        assertThat(battle.stoneOf(7L)).isEqualTo(Stone.BLACK);
        assertThat(battle.stoneOf(12L)).isEqualTo(Stone.WHITE);
    }

    @Test
    void 회원_번호가_128_이상이어도_값으로_비교한다() {
        // Long은 -128~127만 같은 객체를 재사용한다. ==로 비교했다면 여기서 실패한다
        OmokGame battle = new OmokGame("battle", Long.valueOf(1000), Long.valueOf(2000), START);

        assertThat(battle.stoneOf(Long.valueOf(1000))).isEqualTo(Stone.BLACK);
    }

    // 판을 만든 지 seconds초 뒤
    private static Instant after(long seconds) {
        return START.plusSeconds(seconds);
    }

    @Test
    void 대전_판은_만든_시각부터_30초가_흑의_마감이다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        assertThat(battle.getDeadline()).isEqualTo(after(30));
    }

    @Test
    void 마감_전이면_아무것도_바뀌지_않는다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        assertThat(battle.timeOutIfExpired(after(29))).isFalse();
        assertThat(battle.getTurn()).isEqualTo(Stone.BLACK);
    }

    @Test
    void 마감이_지나면_돌_없이_차례만_넘어가고_상대의_마감이_새로_정해진다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        assertThat(battle.timeOutIfExpired(after(31))).isTrue();

        assertThat(battle.getTurn()).isEqualTo(Stone.WHITE);
        assertThat(battle.getMoves()).isEmpty();
        assertThat(battle.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(battle.getDeadline()).isEqualTo(after(61));
    }

    @Test
    void 돌을_두면_다음_사람의_마감이_둔_시각부터_30초다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        battle.place(Stone.BLACK, 7, 7, after(10));

        assertThat(battle.getDeadline()).isEqualTo(after(40));
        // 흑의 옛 마감(30초)이 지나도 백의 마감 전이면 그대로다
        assertThat(battle.timeOutIfExpired(after(31))).isFalse();
    }

    @Test
    void 같은_사람이_3번_연속_시간을_넘기면_상대가_이긴다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        // 흑 넘김 → 백 둠 → 흑 넘김 → 백 둠 → 흑 넘김
        battle.timeOutIfExpired(after(30));
        battle.place(Stone.WHITE, 0, 0, after(31));
        battle.timeOutIfExpired(after(61));
        battle.place(Stone.WHITE, 0, 1, after(62));
        battle.timeOutIfExpired(after(92));

        assertThat(battle.getStatus()).isEqualTo(GameStatus.WHITE_WIN);
        assertThat(battle.isTimedOut()).isTrue();
        assertThat(battle.getDeadline()).isNull();
        // 끝난 뒤에는 시간이 더 지나도 결과가 그대로다
        assertThat(battle.timeOutIfExpired(after(3600))).isFalse();
        assertThat(battle.getStatus()).isEqualTo(GameStatus.WHITE_WIN);
    }

    @Test
    void 두_사람이_번갈아_넘긴_것은_연속이_아니라_3번이어도_계속된다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        // 흑 넘김 → 백 넘김 → 흑 넘김: 흑 2번, 백 1번
        battle.timeOutIfExpired(after(30));
        battle.timeOutIfExpired(after(60));
        battle.timeOutIfExpired(after(90));

        assertThat(battle.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(battle.getTurn()).isEqualTo(Stone.WHITE);
    }

    @Test
    void 사이에_한_수라도_두면_연속_횟수가_처음부터다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        // 흑 넘김 → 백 둠 → 흑 넘김 → 백 둠 → 흑 둠 → 백 둠 → 흑 넘김: 흑은 연속 1번
        battle.timeOutIfExpired(after(30));
        battle.place(Stone.WHITE, 0, 0, after(31));
        battle.timeOutIfExpired(after(61));
        battle.place(Stone.WHITE, 0, 1, after(62));
        battle.place(Stone.BLACK, 7, 7, after(63));
        battle.place(Stone.WHITE, 0, 2, after(64));
        battle.timeOutIfExpired(after(94));

        assertThat(battle.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(battle.isTimedOut()).isFalse();
    }

    @Test
    void 마감이_지났어도_시간_초과로_처리되기_전에_두면_받아들이고_연속_횟수가_처음부터다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        // 흑 넘김 → 백 둠 → 흑 넘김 → 백 둠: 흑은 연속 2번, 다음 흑 마감은 92초
        battle.timeOutIfExpired(after(30));
        battle.place(Stone.WHITE, 0, 0, after(31));
        battle.timeOutIfExpired(after(61));
        battle.place(Stone.WHITE, 0, 1, after(62));

        // 92초 마감이 지났지만 감시자가 아직 보기 전인 95초에 흑이 둔다
        battle.place(Stone.BLACK, 7, 7, after(95));

        assertThat(battle.getBoard().snapshot()[7][7]).isEqualTo(Stone.BLACK);
        assertThat(battle.getDeadline()).isEqualTo(after(125));
        // 흑의 연속 횟수가 0이 됐으므로, 이번에 흑이 넘겨도 1번째라 판이 이어진다
        battle.place(Stone.WHITE, 0, 2, after(96));
        battle.timeOutIfExpired(after(126));
        assertThat(battle.getStatus()).isEqualTo(GameStatus.PLAYING);
    }

    @Test
    void 돌을_둬서_이기면_마감이_없어진다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        for (int col = 0; col < 4; col++) {
            battle.place(Stone.BLACK, 7, col, START);
            battle.place(Stone.WHITE, 0, col, START);
        }

        battle.place(Stone.BLACK, 7, 4, START);

        assertThat(battle.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
        assertThat(battle.getDeadline()).isNull();
        assertThat(battle.timeOutIfExpired(after(3600))).isFalse();
    }

    private static void assertNotPlayer(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_NOT_PLAYER_EXCEPTION);
    }

    @Test
    void 돌을_두거나_시간을_넘길_때마다_판_버전이_1씩_오른다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        assertThat(battle.getVersion()).isZero();

        battle.place(Stone.BLACK, 7, 7, after(1));
        assertThat(battle.getVersion()).isEqualTo(1);

        battle.timeOutIfExpired(after(31));
        assertThat(battle.getVersion()).isEqualTo(2);
    }

    @Test
    void 판이_바뀌지_않으면_판_버전도_그대로다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.place(Stone.BLACK, 7, 7, after(1));

        // 마감 전 확인, 상대 차례에 두기, 돌이 있는 자리에 두기
        battle.timeOutIfExpired(after(2));
        assertThatThrownBy(() -> battle.place(Stone.BLACK, 0, 0, after(3))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> battle.place(Stone.WHITE, 7, 7, after(3))).isInstanceOf(BusinessException.class);

        assertThat(battle.getVersion()).isEqualTo(1);
    }

    @Test
    void 대전에서_기권하면_상대가_이기고_마감이_없어진다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        battle.resignBy(7L);

        assertThat(battle.getStatus()).isEqualTo(GameStatus.WHITE_WIN);
        assertThat(battle.isResigned()).isTrue();
        assertThat(battle.getDeadline()).isNull();
        assertThat(battle.getVersion()).isEqualTo(1);
        // 끝난 판이라 시간이 지나도 결과가 그대로다
        assertThat(battle.timeOutIfExpired(after(3600))).isFalse();
    }

    @Test
    void 대전에서_상대_차례에도_기권할_수_있다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        battle.resignBy(12L);

        assertThat(battle.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
    }

    @Test
    void 대전_판의_참가자가_아니면_기권할_수_없다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        assertNotPlayer(() -> battle.resignBy(20L));
        assertThat(battle.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(battle.getVersion()).isZero();
    }

    @Test
    void 끝난_대전_판에서는_기권할_수_없다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.resignBy(7L);

        assertThatThrownBy(() -> battle.resignBy(12L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
        assertThat(battle.getStatus()).isEqualTo(GameStatus.WHITE_WIN);
    }

    private static void assertErrorCode(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }

    // 흑이 (7,7)에 둬서 백 차례인 대전 판
    private OmokGame battleAfterBlackMove() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.place(Stone.BLACK, 7, 7, after(1));
        return battle;
    }

    @Test
    void 마지막_수를_둔_사람이_무르기를_요청하면_판에_요청이_담기고_차례는_그대로다() {
        OmokGame battle = battleAfterBlackMove();

        battle.requestUndo(7L);

        assertThat(battle.getUndoRequestedBy()).isEqualTo(Stone.BLACK);
        assertThat(battle.getTurn()).isEqualTo(Stone.WHITE);
        assertThat(battle.getMoves()).hasSize(1);
        assertThat(battle.getDeadline()).isEqualTo(after(31));
        assertThat(battle.getVersion()).isEqualTo(2);
    }

    @Test
    void 무르기를_수락하면_요청한_사람의_수가_빠지고_그_사람_차례로_마감이_새로_정해진다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);

        battle.acceptUndo(12L, after(10));

        assertThat(battle.getMoves()).isEmpty();
        assertThat(battle.getBoard().snapshot()[7][7]).isNull();
        assertThat(battle.getTurn()).isEqualTo(Stone.BLACK);
        assertThat(battle.getDeadline()).isEqualTo(after(40));
        assertThat(battle.getUndoRequestedBy()).isNull();
        assertThat(battle.getVersion()).isEqualTo(3);
    }

    @Test
    void 무르기를_거절하면_판은_그대로고_요청만_없어진다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);

        battle.rejectUndo(12L);

        assertThat(battle.getMoves()).hasSize(1);
        assertThat(battle.getTurn()).isEqualTo(Stone.WHITE);
        assertThat(battle.getUndoRequestedBy()).isNull();
        assertThat(battle.getVersion()).isEqualTo(3);
    }

    @Test
    void 내_차례에는_무르기를_요청할_수_없다() {
        OmokGame battle = battleAfterBlackMove();

        // 마지막 수는 흑의 것이라 백은 무를 수가 없다
        assertErrorCode(() -> battle.requestUndo(12L), ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
        assertThat(battle.getVersion()).isEqualTo(1);
    }

    @Test
    void 상대가_시간을_넘겨_내_차례로_돌아오면_무르기를_요청할_수_없다() {
        OmokGame battle = battleAfterBlackMove();
        battle.timeOutIfExpired(after(31));

        assertErrorCode(() -> battle.requestUndo(7L), ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
    }

    @Test
    void 내가_시간을_넘겨_상대_차례가_됐어도_마지막_수가_상대_돌이면_무를_수_없다() {
        // 흑 둠 → 백 둠 → 흑 시간 초과: 지금 백 차례지만 마지막 돌은 백의 것이다
        OmokGame battle = battleAfterBlackMove();
        battle.place(Stone.WHITE, 0, 0, after(2));
        battle.timeOutIfExpired(after(32));

        assertErrorCode(() -> battle.requestUndo(7L), ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
        assertThat(battle.getMoves()).hasSize(2);
    }

    @Test
    void 둔_수가_없으면_무르기를_요청할_수_없다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        assertErrorCode(() -> battle.requestUndo(12L), ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
    }

    @Test
    void 답을_받기_전에_또_요청할_수_없다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);

        assertErrorCode(() -> battle.requestUndo(7L), ErrorCode.OMOK_UNDO_ALREADY_REQUESTED_EXCEPTION);
    }

    @Test
    void 거절된_수로는_다시_요청할_수_없다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);
        battle.rejectUndo(12L);
        long versionAfterReject = battle.getVersion();

        assertErrorCode(() -> battle.requestUndo(7L), ErrorCode.OMOK_UNDO_ALREADY_REQUESTED_EXCEPTION);
        assertThat(battle.getVersion()).isEqualTo(versionAfterReject);
        assertThat(battle.getUndoRequestedBy()).isNull();
    }

    @Test
    void 거절된_뒤_새_수를_두면_그_수로는_다시_요청할_수_있다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);
        battle.rejectUndo(12L);
        battle.place(Stone.WHITE, 0, 0, after(3));
        battle.place(Stone.BLACK, 7, 8, after(4));

        battle.requestUndo(7L);

        assertThat(battle.getUndoRequestedBy()).isEqualTo(Stone.BLACK);
    }

    @Test
    void 요청받은_사람이_답_대신_두면_마지막_돌이_상대_것이라_다시_요청할_수_없다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);
        battle.place(Stone.WHITE, 0, 0, after(3));

        assertErrorCode(() -> battle.requestUndo(7L), ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
    }

    @Test
    void 요청받은_사람이_시간을_넘기면_내_차례라_다시_요청할_수_없다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);
        battle.timeOutIfExpired(after(31));

        assertErrorCode(() -> battle.requestUndo(7L), ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
    }

    @Test
    void 받은_요청이_없으면_수락하거나_거절할_수_없다() {
        OmokGame battle = battleAfterBlackMove();

        assertErrorCode(() -> battle.acceptUndo(12L, after(2)), ErrorCode.OMOK_UNDO_NOT_REQUESTED_EXCEPTION);
        assertErrorCode(() -> battle.rejectUndo(12L), ErrorCode.OMOK_UNDO_NOT_REQUESTED_EXCEPTION);
    }

    @Test
    void 자기가_보낸_요청은_자기가_수락할_수_없다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);

        assertErrorCode(() -> battle.acceptUndo(7L, after(2)), ErrorCode.OMOK_UNDO_NOT_REQUESTED_EXCEPTION);
        assertThat(battle.getMoves()).hasSize(1);
    }

    @Test
    void 요청받은_사람이_답_대신_두면_요청이_없어진다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);

        battle.place(Stone.WHITE, 0, 0, after(5));

        assertThat(battle.getUndoRequestedBy()).isNull();
        assertErrorCode(() -> battle.acceptUndo(12L, after(6)), ErrorCode.OMOK_UNDO_NOT_REQUESTED_EXCEPTION);
    }

    @Test
    void 요청받은_사람이_시간을_넘기면_요청이_없어지고_무르지_않은_채_요청한_사람_차례가_된다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);

        battle.timeOutIfExpired(after(31));

        assertThat(battle.getUndoRequestedBy()).isNull();
        assertThat(battle.getMoves()).hasSize(1);
        assertThat(battle.getTurn()).isEqualTo(Stone.BLACK);
    }

    @Test
    void 무르기를_요청한_뒤_기권하면_요청이_없어진다() {
        OmokGame battle = battleAfterBlackMove();
        battle.requestUndo(7L);

        battle.resignBy(12L);

        assertThat(battle.getUndoRequestedBy()).isNull();
    }

    @Test
    void 끝난_대전_판에서는_무르기를_요청할_수_없다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        for (int col = 0; col < 4; col++) {
            battle.place(Stone.BLACK, 7, col, START);
            battle.place(Stone.WHITE, 0, col, START);
        }
        battle.place(Stone.BLACK, 7, 4, START);

        assertErrorCode(() -> battle.requestUndo(7L), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
    }

    @Test
    void 끝난_대전_판에서는_무르기에_답할_수_없다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.place(Stone.BLACK, 7, 7, START);
        battle.requestUndo(7L);
        battle.resignBy(7L);

        assertErrorCode(() -> battle.acceptUndo(12L, START), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
        assertErrorCode(() -> battle.rejectUndo(12L), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
    }

    // ===== 대국 중 연결 끊김: 30초 안에 다시 접속하지 않으면 진다 (#178) =====

    @Test
    void 연결이_끊기면_30초_안에_다시_접속해야_한다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        battle.disconnect(7L, START);

        assertThat(battle.getReconnectDeadlines()).containsExactly(Map.entry(Stone.BLACK, START.plusSeconds(30)));
        assertThat(battle.getStatus()).isEqualTo(GameStatus.PLAYING);
        assertThat(battle.getVersion()).isEqualTo(1);
    }

    @Test
    void 다시_끊겨도_다시_접속할_시각을_늦추지_않는다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.disconnect(7L, START);

        battle.disconnect(7L, START.plusSeconds(10));

        assertThat(battle.getReconnectDeadlines()).containsEntry(Stone.BLACK, START.plusSeconds(30));
        assertThat(battle.getVersion()).isEqualTo(1);
    }

    @Test
    void 다시_접속하면_기다리지_않는다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.disconnect(7L, START);

        battle.reconnect(7L);

        assertThat(battle.getReconnectDeadlines()).isEmpty();
        assertThat(battle.getVersion()).isEqualTo(2);
        assertThat(battle.leaveIfReconnectExpired(START.plusSeconds(60))).isFalse();
    }

    @Test
    void 끊긴_적_없이_접속하면_판은_그대로다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);

        battle.reconnect(7L);

        assertThat(battle.getVersion()).isZero();
    }

    @Test
    void 다시_접속할_시각이_지나면_끊긴_사람이_진다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.disconnect(7L, START);

        assertThat(battle.leaveIfReconnectExpired(START.plusSeconds(29))).isFalse();
        assertThat(battle.leaveIfReconnectExpired(START.plusSeconds(30))).isTrue();

        assertThat(battle.getStatus()).isEqualTo(GameStatus.WHITE_WIN);
        assertThat(battle.isDisconnected()).isTrue();
        assertThat(battle.getDeadline()).isNull();
        assertThat(battle.getReconnectDeadlines()).isEmpty();
        assertThat(battle.isReconnectExpired(START.plusSeconds(60))).isFalse();
    }

    @Test
    void 둘_다_끊겨_시각이_지나면_먼저_끊긴_사람이_진다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.disconnect(12L, START);
        battle.disconnect(7L, START.plusSeconds(5));

        battle.leaveIfReconnectExpired(START.plusSeconds(40));

        assertThat(battle.getStatus()).isEqualTo(GameStatus.BLACK_WIN);
    }

    @Test
    void 끊긴_동안에도_상대는_둘_수_있다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.place(Stone.BLACK, 7, 7, START);
        battle.disconnect(7L, START);

        battle.place(Stone.WHITE, 0, 0, START);

        assertThat(battle.getMoves()).hasSize(2);
        assertThat(battle.getReconnectDeadlines()).containsKey(Stone.BLACK);
    }

    @Test
    void 끝난_대전_판에는_끊김을_적지_않는다() {
        OmokGame battle = new OmokGame("battle", 7L, 12L, START);
        battle.resignBy(7L);

        assertErrorCode(() -> battle.disconnect(12L, START), ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
    }
}
