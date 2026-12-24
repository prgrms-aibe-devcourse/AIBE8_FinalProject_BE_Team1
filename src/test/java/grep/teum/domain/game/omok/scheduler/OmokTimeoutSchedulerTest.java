package grep.teum.domain.game.omok.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.game.omok.controller.OmokBoardPublisher;
import grep.teum.domain.game.omok.controller.OmokSocketSender;
import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.mapper.OmokMapper;
import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.omok.repository.OmokInviteRepository;
import grep.teum.domain.game.omok.repository.OmokMatchRepository;
import grep.teum.domain.game.omok.repository.OmokSessionRepository;
import grep.teum.domain.game.omok.service.OmokAi;
import grep.teum.domain.game.omok.service.OmokBattleService;
import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.domain.game.omok.service.OmokMatchService;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.domain.member.service.MemberService;
import java.io.IOException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

class OmokTimeoutSchedulerTest {

    private final OmokSessionRepository omokSessionRepository = new OmokSessionRepository();
    private final OmokGameRepository omokGameRepository = new OmokGameRepository();
    private final GameRecordService gameRecordService = mock(GameRecordService.class);
    private final OmokMatchService omokMatchService = new OmokMatchService(
            omokGameRepository,
            new OmokMatchRepository(),
            new OmokInviteRepository(),
            new OmokSessionRepository(),
            mock(GameRecordService.class),
            mock(FriendService.class),
            mock(MemberService.class));
    private final OmokBattleService omokBattleService =
            new OmokBattleService(omokGameRepository, new OmokMapper(), gameRecordService, new OmokAi());
    private final OmokTimeoutScheduler scheduler = new OmokTimeoutScheduler(
            omokBattleService,
            new OmokBoardPublisher(
                    new OmokSocketSender(
                            omokSessionRepository, JsonMapper.builder().build()),
                    gameRecordService));

    // 회원의 연결을 흉내 내어 연결 목록에 넣는다
    private WebSocketSession connect(Long memberId) {
        WebSocketSession session = mock(WebSocketSession.class);
        omokSessionRepository.save(memberId, session);
        return session;
    }

    // 두 회원을 매칭해 판을 만든다. 앞 사람이 흑이다
    private OmokGame match(Long black, Long white) {
        omokMatchService.match(black);
        return omokMatchService.match(white).orElseThrow().game();
    }

    private String lastSentTo(WebSocketSession session) throws IOException {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(captor.capture());
        return captor.getValue().getPayload();
    }

    @Test
    void 마감이_지난_판은_두_사람에게_차례가_넘어간_판을_보낸다() throws IOException {
        WebSocketSession black = connect(7L);
        WebSocketSession white = connect(12L);
        OmokGame game = match(7L, 12L);

        scheduler.timeOutExpiredGames(game.getDeadline().plusSeconds(1));

        assertThat(lastSentTo(black))
                .isEqualTo(lastSentTo(white))
                .startsWith("{\"type\":\"BOARD\",")
                .contains("\"turn\":\"WHITE\"", "\"version\":1");
    }

    @Test
    void 마감_전에는_아무것도_보내지_않는다() throws IOException {
        WebSocketSession black = connect(7L);
        OmokGame game = match(7L, 12L);

        scheduler.timeOutExpiredGames(game.getDeadline().minusSeconds(1));

        verify(black, never()).sendMessage(any());
    }

    @Test
    void 한_사람에게_못_보내도_상대와_다른_판에는_보내고_실패는_마지막에_던진다() throws IOException {
        // 판 1: 7번(흑)의 연결이 깨졌다. 판 2: 20번·21번은 정상
        WebSocketSession brokenBlack = connect(7L);
        WebSocketSession white = connect(12L);
        WebSocketSession otherBlack = connect(20L);
        WebSocketSession otherWhite = connect(21L);
        doThrow(new IOException("끊긴 연결")).when(brokenBlack).sendMessage(any());
        OmokGame first = match(7L, 12L);
        OmokGame second = match(20L, 21L);
        Instant afterBoth = latest(first, second).plusSeconds(1);

        assertThatThrownBy(() -> scheduler.timeOutExpiredGames(afterBoth))
                .isInstanceOf(IllegalStateException.class)
                .satisfies(e -> assertThat(e.getSuppressed()).hasSize(1));

        assertThat(lastSentTo(white)).contains("\"type\":\"BOARD\"");
        assertThat(lastSentTo(otherBlack)).contains("\"type\":\"BOARD\"");
        assertThat(lastSentTo(otherWhite)).contains("\"type\":\"BOARD\"");
    }

    @Test
    void 보내다_RuntimeException이_나도_다른_판에는_보낸다() throws IOException {
        // 같은 연결에 동시에 쓰는 등 Tomcat이 IllegalStateException을 던지는 경우
        WebSocketSession brokenBlack = connect(7L);
        connect(12L);
        WebSocketSession otherWhite = connect(21L);
        connect(20L);
        doThrow(new IllegalStateException("이미 닫힌 연결")).when(brokenBlack).sendMessage(any());
        OmokGame first = match(7L, 12L);
        OmokGame second = match(20L, 21L);

        assertThatThrownBy(() ->
                        scheduler.timeOutExpiredGames(latest(first, second).plusSeconds(1)))
                .isInstanceOf(IllegalStateException.class);

        assertThat(lastSentTo(otherWhite)).contains("\"type\":\"BOARD\"");
    }

    @Test
    void 전적을_남기지_못한_판도_보내고_다른_판도_처리한_뒤_실패를_던진다() throws IOException {
        WebSocketSession black = connect(7L);
        WebSocketSession otherWhite = connect(21L);
        OmokGame first = match(7L, 12L);
        OmokGame second = match(20L, 21L);
        // 두 판 모두 흑이 2번 넘기고 백이 둔 상태. 한 번 더 넘기면 두 판 모두 시간패로 끝난다
        for (int col = 0; col < 2; col++) {
            scheduler.timeOutExpiredGames(latest(first, second).plusSeconds(1));
            omokBattleService.move(12L, 0, col);
            omokBattleService.move(21L, 0, col);
        }
        doThrow(new IllegalStateException("DB 연결 끊김")).when(gameRecordService).save(any());
        Instant bothExpired = latest(first, second).plusSeconds(1);

        assertThatThrownBy(() -> scheduler.timeOutExpiredGames(bothExpired))
                .isInstanceOf(IllegalStateException.class)
                .satisfies(e -> assertThat(e.getSuppressed()).hasSize(2));

        assertThat(lastOf(black)).contains("\"status\":\"WHITE_WIN\"");
        assertThat(lastOf(otherWhite)).contains("\"status\":\"WHITE_WIN\"");
    }

    // 두 판 모두 마감이 지난 시각을 고르려고 늦은 쪽 마감을 쓴다
    private static Instant latest(OmokGame a, OmokGame b) {
        return a.getDeadline().isAfter(b.getDeadline()) ? a.getDeadline() : b.getDeadline();
    }

    @Test
    void 일초마다_돈다() throws NoSuchMethodException {
        Scheduled scheduled =
                OmokTimeoutScheduler.class.getMethod("timeOutExpiredGames").getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.fixedRate()).isEqualTo(1000);
    }

    // 그 연결로 보낸 편지 중 마지막 것
    private String lastOf(WebSocketSession session) throws IOException {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session, atLeastOnce()).sendMessage(captor.capture());
        return captor.getValue().getPayload();
    }

    @Test
    void 같은_사람이_3번_연속_넘겨_끝난_판은_시간승으로_보낸다() throws IOException {
        WebSocketSession black = connect(7L);
        WebSocketSession white = connect(12L);
        OmokGame game = match(7L, 12L);

        // 흑 넘김 → 백 둠, 두 번 되풀이한 뒤 흑이 한 번 더 넘긴다
        for (int col = 0; col < 2; col++) {
            scheduler.timeOutExpiredGames(game.getDeadline().plusSeconds(1));
            omokBattleService.move(12L, 0, col);
        }
        scheduler.timeOutExpiredGames(game.getDeadline().plusSeconds(1));

        assertThat(lastOf(black))
                .isEqualTo(lastOf(white))
                .contains("\"status\":\"WHITE_WIN\"", "\"timedOut\":true", "\"deadline\":null");
        // 차례만 넘어간 두 번은 남기지 않고, 끝난 판만 한 번 남긴다
        ArgumentCaptor<OmokBoardResult> saved = ArgumentCaptor.forClass(OmokBoardResult.class);
        verify(gameRecordService, times(1)).save(saved.capture());
        assertThat(saved.getValue().game().status()).isEqualTo(GameStatus.WHITE_WIN);
    }

    @Test
    void 끊긴_사람이_다시_접속하지_않으면_상대에게_연결_끊김승_판을_보낸다() throws IOException {
        WebSocketSession white = connect(12L);
        OmokGame game = match(7L, 12L);
        omokBattleService.disconnect(7L);

        scheduler.timeOutExpiredGames(
                game.getDeadline().plus(OmokGame.RECONNECT_TIME).plusSeconds(1));

        assertThat(lastOf(white)).contains("\"status\":\"WHITE_WIN\"", "\"disconnected\":true");
        verify(gameRecordService).save(any());
    }
}
