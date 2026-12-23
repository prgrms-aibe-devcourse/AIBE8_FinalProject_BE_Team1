package grep.teum.domain.game.omok.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import grep.teum.domain.game.omok.controller.OmokBoardPublisher;
import grep.teum.domain.game.omok.controller.OmokSocketSender;
import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.dto.Position;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.domain.game.omok.mapper.OmokMapper;
import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.omok.repository.OmokMatchRepository;
import grep.teum.domain.game.omok.repository.OmokSessionRepository;
import grep.teum.domain.game.omok.service.OmokAi;
import grep.teum.domain.game.omok.service.OmokBattleService;
import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.domain.game.omok.service.OmokMatchService;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.global.exception.BusinessException;
import java.io.IOException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

class OmokAiSchedulerTest {

    private static final Long MEMBER_ID = 7L;

    private final OmokSessionRepository omokSessionRepository = new OmokSessionRepository();
    private final OmokGameRepository omokGameRepository = new OmokGameRepository();
    private final GameRecordService gameRecordService = mock(GameRecordService.class);
    private final OmokMatchService omokMatchService =
            new OmokMatchService(omokGameRepository, new OmokMatchRepository(), gameRecordService);
    private final OmokBattleService omokBattleService =
            new OmokBattleService(omokGameRepository, new OmokMapper(), gameRecordService, new OmokAi());
    private final OmokSocketSender omokSocketSender =
            new OmokSocketSender(omokSessionRepository, JsonMapper.builder().build());
    private final OmokBoardPublisher omokBoardPublisher = new OmokBoardPublisher(omokSocketSender, gameRecordService);
    private final OmokAiScheduler scheduler =
            new OmokAiScheduler(omokMatchService, omokBattleService, omokSocketSender, omokBoardPublisher);

    private WebSocketSession connect(Long memberId) {
        WebSocketSession session = mock(WebSocketSession.class);
        omokSessionRepository.save(memberId, session);
        return session;
    }

    private String lastSentTo(WebSocketSession session) throws IOException {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session, atLeastOnce()).sendMessage(captor.capture());
        return captor.getValue().getPayload();
    }

    // 기다리기 시작한 회원을 시간이 지난 것으로 보고 AI와 붙인다
    private OmokGame matchWithAi(Long memberId) throws IOException {
        omokMatchService.match(memberId);
        scheduler.matchWithAi(afterWait());
        String gameId = omokGameRepository.findGameIdByMemberId(memberId).orElseThrow();
        return omokGameRepository.findById(gameId).orElseThrow();
    }

    private Instant afterWait() {
        return Instant.now().plus(OmokMatchService.AI_MATCH_WAIT);
    }

    private Instant afterThinking() {
        return Instant.now().plus(OmokBattleService.AI_THINKING_TIME);
    }

    @Test
    void 기다린_시간이_모자라면_AI와_붙이지_않는다() throws IOException {
        WebSocketSession session = connect(MEMBER_ID);
        omokMatchService.match(MEMBER_ID);

        scheduler.matchWithAi(Instant.now());

        verify(session, never()).sendMessage(any());
        assertThat(omokGameRepository.findAll()).isEmpty();
    }

    @Test
    void 오래_기다리면_회원이_흑인_AI_판이_생기고_상대가_AI라고_알린다() throws IOException {
        WebSocketSession session = connect(MEMBER_ID);

        OmokGame game = matchWithAi(MEMBER_ID);

        assertThat(game.getBlackMemberId()).isEqualTo(MEMBER_ID);
        assertThat(game.isAgainstAi()).isTrue();
        assertThat(lastSentTo(session)).contains("\"type\":\"MATCHED\"", "\"stone\":\"BLACK\"", "오목 AI");
    }

    @Test
    void 기다리다_취소하면_AI와_붙이지_않는다() throws IOException {
        omokMatchService.match(MEMBER_ID);
        omokMatchService.cancel(MEMBER_ID);

        scheduler.matchWithAi(afterWait());

        assertThat(omokGameRepository.findAll()).isEmpty();
    }

    @Test
    void 두_회원이_동시에_각자_AI와_둘_수_있다() throws IOException {
        OmokGame first = matchWithAi(MEMBER_ID);
        OmokGame second = matchWithAi(12L);
        omokBattleService.move(MEMBER_ID, 7, 7);
        omokBattleService.move(12L, 7, 7);

        scheduler.moveAi(afterThinking());

        assertThat(first.getMoves()).hasSize(2);
        assertThat(second.getMoves()).hasSize(2);
    }

    @Test
    void AI는_생각하는_시간이_지나야_두고_한_번만_둔다() throws IOException {
        WebSocketSession session = connect(MEMBER_ID);
        OmokGame game = matchWithAi(MEMBER_ID);
        omokBattleService.move(MEMBER_ID, 7, 7);

        scheduler.moveAi(Instant.now());
        assertThat(game.getMoves()).hasSize(1);

        scheduler.moveAi(afterThinking());
        scheduler.moveAi(afterThinking());
        assertThat(game.getMoves()).hasSize(2);
        assertThat(game.getTurn()).isEqualTo(Stone.BLACK);
        assertThat(lastSentTo(session)).contains("\"type\":\"BOARD\"", "\"turn\":\"BLACK\"");
    }

    @Test
    void 사람끼리_두는_판에는_AI가_두지_않는다() {
        omokMatchService.match(MEMBER_ID);
        OmokGame game = omokMatchService.match(12L).orElseThrow().game();
        omokBattleService.move(MEMBER_ID, 7, 7);

        scheduler.moveAi(afterThinking());

        assertThat(game.getMoves()).containsExactly(new Position(7, 7));
    }

    @Test
    void 무르기를_요청하면_AI가_바로_수락한다() throws IOException {
        OmokGame game = matchWithAi(MEMBER_ID);
        omokBattleService.move(MEMBER_ID, 7, 7);

        omokBattleService.requestUndo(MEMBER_ID);

        assertThat(game.getMoves()).isEmpty();
        assertThat(game.getTurn()).isEqualTo(Stone.BLACK);
        assertThat(game.getUndoRequestedBy()).isNull();
    }

    @Test
    void AI와_둔_판은_끝나도_전적에_남기지_않고_다시_매칭할_수_있다() throws IOException {
        WebSocketSession session = connect(MEMBER_ID);
        matchWithAi(MEMBER_ID);

        omokBoardPublisher.publish(omokBattleService.resign(MEMBER_ID));

        assertThat(lastSentTo(session)).contains("\"status\":\"WHITE_WIN\"");
        verify(gameRecordService, never()).save(any());
        assertThatCode(() -> omokMatchService.match(MEMBER_ID)).doesNotThrowAnyException();
    }

    @Test
    void AI가_이기면_판이_끝나고_대국_중이_아니다() throws IOException {
        OmokGame game = matchWithAi(MEMBER_ID);
        // 흑이 네 칸씩 띄어 서로 이어지지 않게 두기만 하면 AI가 이긴다
        for (int i = 0; i < 16 && game.getStatus() == GameStatus.PLAYING; i++) {
            placeIfEmpty(game, i / 4 * 4, i % 4 * 4);
            scheduler.moveAi(afterThinking());
        }

        assertThat(game.getStatus()).isEqualTo(GameStatus.WHITE_WIN);
        assertThatThrownBy(() -> omokBattleService.move(MEMBER_ID, 0, 0)).isInstanceOf(BusinessException.class);
        verify(gameRecordService, never()).save(any());
    }

    private void placeIfEmpty(OmokGame game, int row, int col) {
        if (game.getBoard().isEmpty(row, col)) {
            omokBattleService.move(MEMBER_ID, row, col);
        }
    }

    @Test
    void 다시_접속하면_상대가_AI라고_알려_준다() throws IOException {
        matchWithAi(MEMBER_ID);
        OmokBoardResult board = omokBattleService.reconnect(MEMBER_ID).orElseThrow();

        assertThat(omokBattleService.resumeOf(MEMBER_ID, board).white()).isEqualTo(OmokAi.PLAYER);
    }
}
