package grep.teum.domain.game.omok.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.mapper.OmokMapper;
import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.omok.repository.OmokInviteRepository;
import grep.teum.domain.game.omok.repository.OmokMatchRepository;
import grep.teum.domain.game.omok.repository.OmokSessionRepository;
import grep.teum.domain.game.omok.service.OmokAi;
import grep.teum.domain.game.omok.service.OmokBattleService;
import grep.teum.domain.game.omok.service.OmokMatchService;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.enums.OmokTier;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.service.MemberService;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

class OmokWebSocketHandlerTest {

    private static final TextMessage MATCH = new TextMessage("{\"type\":\"MATCH\"}");

    private final OmokSessionRepository omokSessionRepository = new OmokSessionRepository();
    private final OmokGameRepository omokGameRepository = new OmokGameRepository();
    private final OmokMatchRepository omokMatchRepository = new OmokMatchRepository();
    private final GameRecordService gameRecordService = mock(GameRecordService.class);
    private final FriendService friendService = mock(FriendService.class);
    private final MemberService memberService = mock(MemberService.class);
    private final OmokMatchService omokMatchService = new OmokMatchService(
            omokGameRepository,
            omokMatchRepository,
            new OmokInviteRepository(),
            omokSessionRepository,
            gameRecordService,
            friendService,
            memberService);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final OmokSocketSender omokSocketSender = new OmokSocketSender(omokSessionRepository, jsonMapper);
    private final OmokWebSocketHandler handler = new OmokWebSocketHandler(
            omokSessionRepository,
            omokMatchService,
            new OmokBattleService(omokGameRepository, new OmokMapper(), gameRecordService, new OmokAi()),
            omokSocketSender,
            new OmokBoardPublisher(omokSocketSender, gameRecordService),
            jsonMapper);

    // 문지기가 memberId를 적어 둔 연결을 흉내 내고, 연결 목록에 넣는다
    private WebSocketSession connect(Long memberId) throws Exception {
        WebSocketSession session = mock(WebSocketSession.class);
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("memberId", memberId);
        when(session.getAttributes()).thenReturn(attributes);
        handler.afterConnectionEstablished(session);
        return session;
    }

    // 같은 회원이 다른 탭으로 한 번 더 접속한다 (연결 목록은 새 연결로 바뀐다)
    private WebSocketSession connectAgain(WebSocketSession oldSession) throws Exception {
        return connect((Long) oldSession.getAttributes().get("memberId"));
    }

    // 그 연결로 보낸 편지 하나를 꺼낸다
    private String sentTo(WebSocketSession session) throws Exception {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(captor.capture());
        return captor.getValue().getPayload();
    }

    // ===== 예외: 규칙에 안 맞으면 연결을 끊지 않고 ERROR 편지 =====

    @Test
    void 대기_중에_또_누르면_보낸_사람에게만_ERROR_편지가_간다() throws Exception {
        WebSocketSession seven = connect(7L);
        handler.handleTextMessage(seven, MATCH);

        handler.handleTextMessage(seven, MATCH);

        assertThat(sentTo(seven))
                .isEqualTo("{\"type\":\"ERROR\",\"code\":\"OMOK_ALREADY_WAITING_EXCEPTION\","
                        + "\"message\":\"이미 대기열에서 대기 중입니다.\"}");
        verify(seven, never()).close(any());
    }

    // ===== 정상: 혼자면 조용히 기다리고, 둘이면 둘 다 MATCHED =====

    @Test
    void 혼자_누르면_아무_편지도_가지_않는다() throws Exception {
        WebSocketSession seven = connect(7L);

        handler.handleTextMessage(seven, MATCH);

        verify(seven, never()).sendMessage(any());
    }

    @Test
    void AI_대전을_누르면_바로_흑으로_MATCHED를_받고_상대는_AI다() throws Exception {
        WebSocketSession seven = connect(7L);

        handler.handleTextMessage(seven, new TextMessage("{\"type\":\"MATCH_AI\"}"));

        assertThat(sentTo(seven)).contains("\"type\":\"MATCHED\"", "\"stone\":\"BLACK\"", "오목 AI");
    }

    @Test
    void 두_명이_누르면_먼저_누른_사람은_흑_나중_사람은_백으로_MATCHED를_받는다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        when(gameRecordService.getPlayer(7L))
                .thenReturn(new GamePlayerResponse("일곱", 1045, OmokTier.JUNIOR, 3, 1, 0, 2, 3));
        when(gameRecordService.getPlayer(12L))
                .thenReturn(new GamePlayerResponse(null, 1000, OmokTier.JUNIOR, 0, 0, 1, 0, 0));

        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);

        String gameId = omokGameRepository.findGameIdByMemberId(7L).orElseThrow();
        // 판을 만든 시각부터 흑의 첫 수 마감을 센다. 화면은 MATCHED의 deadline으로 첫 30초를 센다 (#177)
        String deadline = jsonMapper.writeValueAsString(
                omokGameRepository.findById(gameId).orElseThrow().getDeadline());
        // 두 사람 모두 같은 대국자 정보를 받는다. 탈퇴한 회원은 nickname이 null (#271)
        String players =
                ",\"black\":{\"nickname\":\"일곱\",\"score\":1045,\"tier\":\"JUNIOR\",\"wins\":3,\"losses\":1,\"draws\":0,\"winStreak\":2,\"bestWinStreak\":3},"
                        + "\"white\":{\"nickname\":null,\"score\":1000,\"tier\":\"JUNIOR\",\"wins\":0,\"losses\":0,\"draws\":1,\"winStreak\":0,\"bestWinStreak\":0},\"friendId\":null}";
        assertThat(sentTo(seven))
                .isEqualTo("{\"type\":\"MATCHED\",\"gameId\":\"" + gameId + "\",\"stone\":\"BLACK\",\"deadline\":"
                        + deadline + players);
        assertThat(sentTo(twelve))
                .isEqualTo("{\"type\":\"MATCHED\",\"gameId\":\"" + gameId + "\",\"stone\":\"WHITE\",\"deadline\":"
                        + deadline + players);
    }

    // ===== 연결 끊김: 대기 중에 나가면 줄에서 빠진다 (#193) =====

    @Test
    void 옛_탭이_늦게_끊겨도_새_탭의_대기는_남는다() throws Exception {
        // 7번이 탭 A로 접속 → 탭 B로 다시 접속해 MATCH → 그 뒤에 탭 A가 끊긴다
        WebSocketSession tabA = connect(7L);
        WebSocketSession tabB = connectAgain(tabA);
        handler.handleTextMessage(tabB, MATCH);

        handler.afterConnectionClosed(tabA, CloseStatus.NORMAL);

        assertThat(omokMatchRepository.isWaiting(7L)).isTrue();
    }

    @Test
    void 대기_중에_연결이_끊기면_다음_사람은_혼자_기다린다() throws Exception {
        WebSocketSession seven = connect(7L);
        handler.handleTextMessage(seven, MATCH);
        handler.afterConnectionClosed(seven, CloseStatus.NORMAL);

        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(twelve, MATCH);

        // 끊긴 7번과 판이 만들어지지 않는다
        assertThat(omokMatchRepository.isWaiting(7L)).isFalse();
        assertThat(omokGameRepository.findGameIdByMemberId(12L)).isEmpty();
        verify(twelve, never()).sendMessage(any());
    }

    private static final TextMessage CANCEL = new TextMessage("{\"type\":\"CANCEL\"}");

    @Test
    void 대기_중에_취소하면_줄에서_빠지고_다음_사람은_혼자_기다린다() throws Exception {
        WebSocketSession seven = connect(7L);
        handler.handleTextMessage(seven, MATCH);

        handler.handleTextMessage(seven, CANCEL);

        assertThat(omokMatchRepository.isWaiting(7L)).isFalse();
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(twelve, MATCH);
        assertThat(omokGameRepository.findGameIdByMemberId(12L)).isEmpty();
        verify(seven, never()).sendMessage(any());
        verify(twelve, never()).sendMessage(any());
    }

    @Test
    void 취소한_뒤_다시_누르면_다시_기다린다() throws Exception {
        WebSocketSession seven = connect(7L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(seven, CANCEL);

        handler.handleTextMessage(seven, MATCH);

        assertThat(omokMatchRepository.isWaiting(7L)).isTrue();
    }

    @Test
    void 대기_중이_아닐_때_취소하면_아무_일도_없다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);

        // 이미 매칭된 뒤 늦게 온 취소: 판은 그대로, 에러 편지도 없다
        handler.handleTextMessage(seven, CANCEL);

        assertThat(omokGameRepository.findGameIdByMemberId(7L)).isPresent();
        assertThat(allSentTo(seven)).hasSize(1);
    }

    // ===== 전적을 찾지 못하면 판이 없으니 아무에게도 MATCHED가 가지 않는다 (#271) =====

    @Test
    void 전적을_찾지_못하면_누구에게도_MATCHED가_가지_않는다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        when(gameRecordService.getPlayer(12L)).thenThrow(new IllegalStateException("DB 연결 끊김"));

        assertThatThrownBy(() -> handler.handleTextMessage(twelve, MATCH)).hasMessage("DB 연결 끊김");

        assertThat(omokGameRepository.findAll()).isEmpty();
        verify(seven, never()).sendMessage(any());
        verify(twelve, never()).sendMessage(any());
    }

    // ===== 돌 두기: 두 사람에게 같은 판, 규칙 위반은 보낸 사람에게만 ERROR (#176) =====

    private static TextMessage move(int row, int col) {
        return new TextMessage("{\"type\":\"MOVE\",\"row\":" + row + ",\"col\":" + col + "}");
    }

    // 그 연결로 보낸 편지를 전부 꺼낸다
    private List<String> allSentTo(WebSocketSession session) throws Exception {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session, atLeastOnce()).sendMessage(captor.capture());
        return captor.getAllValues().stream().map(TextMessage::getPayload).toList();
    }

    @Test
    void 상대_차례에_두면_보낸_사람에게만_ERROR가_간다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);

        handler.handleTextMessage(twelve, move(7, 7));

        assertThat(allSentTo(twelve)).last().asString().contains("\"code\":\"OMOK_NOT_YOUR_TURN_EXCEPTION\"");
        // 흑은 MATCHED 하나만 받았다
        assertThat(allSentTo(seven)).hasSize(1);
    }

    @Test
    void 돌을_두면_두_사람_모두_같은_판_전체를_받는다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);

        handler.handleTextMessage(seven, move(7, 7));

        String toBlack = allSentTo(seven).getLast();
        String toWhite = allSentTo(twelve).getLast();
        assertThat(toBlack).isEqualTo(toWhite).startsWith("{\"type\":\"BOARD\",\"game\":{");
        assertThat(toBlack)
                .contains("\"size\":15", "\"turn\":\"WHITE\"", "\"lastMove\":{\"row\":7,\"col\":7}", "\"version\":1");
        // 화면은 이 마감 시각으로 남은 시간을 센다 (#177)
        assertThat(toBlack).containsPattern("\"deadline\":\"[^\"]+Z\"").contains("\"timedOut\":false");
    }

    @Test
    void 기권하면_두_사람_모두_끝난_판을_받는다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);

        handler.handleTextMessage(seven, new TextMessage("{\"type\":\"RESIGN\"}"));

        String toBlack = allSentTo(seven).getLast();
        assertThat(toBlack).isEqualTo(allSentTo(twelve).getLast()).startsWith("{\"type\":\"BOARD\",\"game\":{");
        assertThat(toBlack).contains("\"status\":\"WHITE_WIN\"", "\"resigned\":true", "\"deadline\":null");
    }

    @Test
    void 대국_중이_아닌데_기권하면_보낸_사람에게_ERROR가_간다() throws Exception {
        WebSocketSession seven = connect(7L);

        handler.handleTextMessage(seven, new TextMessage("{\"type\":\"RESIGN\"}"));

        assertThat(sentTo(seven)).contains("\"code\":\"OMOK_NOT_PLAYING_EXCEPTION\"");
    }

    @Test
    void 무르기_요청과_수락이_두_사람에게_판으로_간다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        handler.handleTextMessage(seven, move(7, 7));

        handler.handleTextMessage(seven, new TextMessage("{\"type\":\"UNDO_REQUEST\"}"));
        String requested = allSentTo(twelve).getLast();
        handler.handleTextMessage(twelve, new TextMessage("{\"type\":\"UNDO_ACCEPT\"}"));

        assertThat(requested).contains("\"undoRequestedBy\":\"BLACK\"");
        String accepted = allSentTo(seven).getLast();
        assertThat(accepted).isEqualTo(allSentTo(twelve).getLast());
        assertThat(accepted).contains("\"moves\":[]", "\"turn\":\"BLACK\"", "\"undoRequestedBy\":null");
    }

    @Test
    void 무르기를_거절하면_두_사람에게_요청이_없어진_판이_간다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        handler.handleTextMessage(seven, move(7, 7));
        handler.handleTextMessage(seven, new TextMessage("{\"type\":\"UNDO_REQUEST\"}"));

        handler.handleTextMessage(twelve, new TextMessage("{\"type\":\"UNDO_REJECT\"}"));

        assertThat(allSentTo(seven).getLast())
                .contains("\"undoRequestedBy\":null", "\"turn\":\"WHITE\"", "\"undoRejected\":true");

        // 새 수가 놓이면 거절 표시가 지워진다
        handler.handleTextMessage(twelve, move(0, 0));
        assertThat(allSentTo(seven).getLast()).contains("\"undoRejected\":false");
    }

    // ===== 전적: 끝난 판을 판 잠금 밖에서 남기고, 남기지 못해도 판은 보낸다 (#271) =====

    @Test
    void 두는_중에는_전적에_남기지_않고_끝난_판만_한_번_남긴다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        handler.handleTextMessage(seven, move(7, 7));
        verify(gameRecordService, never()).save(any());

        handler.handleTextMessage(seven, new TextMessage("{\"type\":\"RESIGN\"}"));

        ArgumentCaptor<OmokBoardResult> saved = ArgumentCaptor.forClass(OmokBoardResult.class);
        verify(gameRecordService, times(1)).save(saved.capture());
        assertThat(saved.getValue().game().status()).isEqualTo(GameStatus.WHITE_WIN);
    }

    @Test
    void 끝난_판은_전적을_먼저_남기고_보낸다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);

        handler.handleTextMessage(seven, new TextMessage("{\"type\":\"RESIGN\"}"));

        // 화면이 끝난 판을 받자마자 전적을 다시 불러도 들어가 있다
        InOrder order = inOrder(gameRecordService, seven);
        order.verify(gameRecordService).save(any());
        order.verify(seven).sendMessage(any());
    }

    @Test
    void 전적을_남기지_못해도_두_사람에게_끝난_판을_보내고_실패를_던진다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        doThrow(new IllegalStateException("DB 연결 끊김")).when(gameRecordService).save(any());

        // 로그만 보고 남기지 못한 판을 다시 남길 수 있게 전적 한 줄의 값을 모두 담는다
        String gameId = omokGameRepository.findGameIdByMemberId(7L).orElseThrow();
        assertThatThrownBy(() -> handler.handleTextMessage(seven, new TextMessage("{\"type\":\"RESIGN\"}")))
                .hasMessage("[판 번호 " + gameId + ", 흑 7, 백 12, WHITE_WIN, 0수] 판을 전적에 남기지 못했다")
                .hasRootCauseMessage("DB 연결 끊김");

        assertThat(allSentTo(seven).getLast())
                .isEqualTo(allSentTo(twelve).getLast())
                .contains("\"status\":\"WHITE_WIN\"");
    }

    @Test
    void 전적도_판도_못_보내면_보내기_실패에_전적_실패를_함께_담는다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        doThrow(new IllegalStateException("DB 연결 끊김")).when(gameRecordService).save(any());
        doThrow(new IOException("끊긴 연결")).when(seven).sendMessage(any());

        assertThatThrownBy(() -> handler.handleTextMessage(seven, new TextMessage("{\"type\":\"RESIGN\"}")))
                .isInstanceOf(IOException.class)
                .satisfies(e -> assertThat(e.getSuppressed())
                        .singleElement()
                        .satisfies(saveFailure -> assertThat(saveFailure).hasRootCauseMessage("DB 연결 끊김")));
    }

    // ===== 대국 중 연결 끊김: 상대에게 알리고, 다시 접속하면 이어서 둔다 (#178) =====

    @Test
    void 대국_중에_연결이_끊기면_상대에게_기다리는_판이_간다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);

        handler.afterConnectionClosed(seven, CloseStatus.GOING_AWAY);

        assertThat(allSentTo(twelve).getLast())
                .startsWith("{\"type\":\"BOARD\",")
                .containsPattern("\"reconnectDeadlines\":\\{\"BLACK\":\"[^\"]+Z\"}")
                .contains("\"status\":\"PLAYING\"", "\"disconnected\":false");
    }

    @Test
    void 다시_접속하면_내_색과_판_전체를_받고_상대는_기다림이_끝난_판을_받는다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        handler.handleTextMessage(seven, move(7, 7));
        handler.afterConnectionClosed(seven, CloseStatus.GOING_AWAY);
        when(gameRecordService.getPlayer(7L))
                .thenReturn(new GamePlayerResponse("일곱", 1045, OmokTier.JUNIOR, 3, 1, 0, 2, 3));
        when(gameRecordService.getPlayer(12L))
                .thenReturn(new GamePlayerResponse("열둘", 1000, OmokTier.JUNIOR, 0, 0, 1, 0, 0));

        WebSocketSession sevenAgain = connect(7L);

        // 판(BOARD)을 먼저, 색·대국자가 담긴 RESUMED를 나중에 받는다
        assertThat(allSentTo(sevenAgain)).hasSize(2);
        assertThat(allSentTo(sevenAgain).getLast())
                .startsWith(
                        "{\"type\":\"RESUMED\",\"stone\":\"BLACK\","
                                + "\"black\":{\"nickname\":\"일곱\",\"score\":1045,\"tier\":\"JUNIOR\",\"wins\":3,\"losses\":1,\"draws\":0,\"winStreak\":2,\"bestWinStreak\":3},"
                                + "\"white\":{\"nickname\":\"열둘\",\"score\":1000,\"tier\":\"JUNIOR\",\"wins\":0,\"losses\":0,\"draws\":1,\"winStreak\":0,\"bestWinStreak\":0},\"friendId\":null,\"game\":{")
                .contains("\"moves\":[{\"row\":7,\"col\":7}]", "\"reconnectDeadlines\":{}");
        assertThat(allSentTo(twelve).getLast())
                .startsWith("{\"type\":\"BOARD\",")
                .contains("\"reconnectDeadlines\":{}", "\"version\":3");
    }

    @Test
    void 대국_중에_옛_탭이_늦게_끊겨도_새_탭이_있으면_끊긴_것이_아니다() throws Exception {
        WebSocketSession tabA = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(tabA, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        connectAgain(tabA);
        int sentToTwelve = allSentTo(twelve).size();

        handler.afterConnectionClosed(tabA, CloseStatus.GOING_AWAY);

        String gameId = omokGameRepository.findGameIdByMemberId(7L).orElseThrow();
        assertThat(omokGameRepository.findById(gameId).orElseThrow().getReconnectDeadlines())
                .isEmpty();
        assertThat(allSentTo(twelve)).hasSize(sentToTwelve);
    }

    // 다른 스레드에서 돌린다. 그 스레드에서 난 예외는 failures에 모아 테스트가 확인한다
    private static Thread runInThread(ThrowingRunnable action, Queue<Throwable> failures) {
        Thread thread = new Thread(() -> {
            try {
                action.run();
            } catch (Throwable e) {
                failures.add(e);
            }
        });
        thread.start();
        return thread;
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    @Test
    void 끊김을_적기_전에_다시_접속해도_다시_접속한_사람이_지지_않는다() throws Exception {
        // 7번의 옛 연결이 끊기며 "남은 연결 없음"을 본 직후, 끊김을 적기 전에 멈추게 한다
        OmokBattleService pausingBattleService =
                spy(new OmokBattleService(omokGameRepository, new OmokMapper(), gameRecordService, new OmokAi()));
        CountDownLatch closeChecked = new CountDownLatch(1);
        CountDownLatch resume = new CountDownLatch(1);
        doAnswer(invocation -> {
                    closeChecked.countDown();
                    resume.await();
                    return invocation.callRealMethod();
                })
                .when(pausingBattleService)
                .disconnect(7L);
        OmokWebSocketHandler pausingHandler = new OmokWebSocketHandler(
                omokSessionRepository,
                omokMatchService,
                pausingBattleService,
                omokSocketSender,
                new OmokBoardPublisher(omokSocketSender, gameRecordService),
                jsonMapper);
        WebSocketSession oldSession = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(oldSession, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        WebSocketSession newSession = mock(WebSocketSession.class);
        when(newSession.getAttributes()).thenReturn(new HashMap<>(Map.of("memberId", 7L)));
        Queue<Throwable> failures = new ConcurrentLinkedQueue<>();

        Thread closing =
                runInThread(() -> pausingHandler.afterConnectionClosed(oldSession, CloseStatus.GOING_AWAY), failures);
        closeChecked.await();
        // 끊김을 적기 전에 새 연결이 들어온다. 잠금이 있으면 끊김 처리가 끝날 때까지 막히고(BLOCKED),
        // 없으면 접속을 다 마친(TERMINATED) 뒤에 끊김이 적힌다
        Thread connecting = runInThread(() -> pausingHandler.afterConnectionEstablished(newSession), failures);
        while (connecting.getState() != Thread.State.BLOCKED && connecting.getState() != Thread.State.TERMINATED) {
            Thread.onSpinWait();
        }
        resume.countDown();
        closing.join();
        connecting.join();

        assertThat(failures).isEmpty();
        String gameId = omokGameRepository.findGameIdByMemberId(7L).orElseThrow();
        assertThat(omokGameRepository.findById(gameId).orElseThrow().getReconnectDeadlines())
                .isEmpty();
    }

    @Test
    void 대국자를_찾다_실패해도_상대는_기다림이_끝난_판을_받는다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        handler.afterConnectionClosed(seven, CloseStatus.GOING_AWAY);
        when(gameRecordService.getPlayer(7L)).thenThrow(new IllegalStateException("DB 연결 끊김"));

        assertThatThrownBy(() -> connect(7L)).hasMessage("DB 연결 끊김");

        assertThat(allSentTo(twelve).getLast()).contains("\"reconnectDeadlines\":{}");
    }

    @Test
    void 끊긴_사이_판이_끝났으면_다시_접속해도_아무_편지도_없다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);
        handler.afterConnectionClosed(seven, CloseStatus.GOING_AWAY);
        handler.handleTextMessage(twelve, new TextMessage("{\"type\":\"RESIGN\"}"));

        WebSocketSession sevenAgain = connect(7L);

        verify(sevenAgain, never()).sendMessage(any());
    }

    // ===== 친구 대국 초대와 연결 하나 (#373) =====

    private void makeFriends(Long memberId, Long friendId) {
        when(friendService.existsFriendBetween(memberId, friendId)).thenReturn(true);
        when(friendService.existsFriendBetween(friendId, memberId)).thenReturn(true);
        for (Long id : List.of(memberId, friendId)) {
            Member member = mock(Member.class);
            when(member.getNickname()).thenReturn("회원" + id);
            when(memberService.getMember(id)).thenReturn(member);
        }
    }

    private void handle(WebSocketSession session, String type, Long friendId) throws Exception {
        handler.handleTextMessage(
                session, new TextMessage("{\"type\":\"%s\",\"friendId\":%d}".formatted(type, friendId)));
    }

    @Test
    void 초대하면_두_사람에게_가고_수락하면_상대_번호와_함께_MATCHED가_간다() throws Exception {
        makeFriends(7L, 12L);
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);

        handle(seven, "INVITE", 12L);
        assertThat(sentTo(seven)).contains("\"type\":\"INVITE_SENT\"", "\"friendId\":12", "회원12", "expiresAt");
        assertThat(sentTo(twelve)).contains("\"type\":\"INVITED\"", "\"friendId\":7", "회원7", "expiresAt");

        handle(twelve, "INVITE_ACCEPT", 7L);
        assertThat(allSentTo(seven)).hasSize(2).last().asString().contains("MATCHED", "\"friendId\":12");
        assertThat(allSentTo(twelve)).hasSize(2).last().asString().contains("MATCHED", "\"friendId\":7");
    }

    @Test
    void 거절과_취소와_끊김은_이유와_함께_두_사람에게_간다() throws Exception {
        makeFriends(7L, 12L);
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);

        handle(seven, "INVITE", 12L);
        handle(twelve, "INVITE_REJECT", 7L);
        handle(seven, "INVITE", 12L);
        handle(seven, "INVITE_CANCEL", null);
        handle(seven, "INVITE", 12L);
        handler.afterConnectionClosed(seven, CloseStatus.NORMAL);

        assertThat(allSentTo(twelve))
                .filteredOn(message -> message.contains("INVITE_CLOSED"))
                .containsExactly(
                        "{\"type\":\"INVITE_CLOSED\",\"friendId\":7,\"reason\":\"REJECTED\"}",
                        "{\"type\":\"INVITE_CLOSED\",\"friendId\":7,\"reason\":\"CANCELED\"}",
                        "{\"type\":\"INVITE_CLOSED\",\"friendId\":7,\"reason\":\"DISCONNECTED\"}");
        assertThat(allSentTo(seven))
                .filteredOn(message -> message.contains("INVITE_CLOSED"))
                .hasSize(2);
    }

    @Test
    void 받는_사람에게_보내지_못해도_초대한_사람의_연결은_괜찮다() throws Exception {
        makeFriends(7L, 12L);
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        doThrow(new IOException("끊긴 연결")).when(twelve).sendMessage(any());

        handle(seven, "INVITE", 12L);

        assertThat(sentTo(seven)).contains("INVITE_SENT");
    }

    @Test
    void 다른_창에서_접속하면_앞_연결은_REPLACED로_끊기고_대국과_초대는_이어진다() throws Exception {
        makeFriends(7L, 12L);
        WebSocketSession oldSeven = connect(7L);
        WebSocketSession twelve = connect(12L);
        handle(oldSeven, "INVITE", 12L);

        WebSocketSession newSeven = connectAgain(oldSeven);
        handler.afterConnectionClosed(oldSeven, OmokWebSocketHandler.REPLACED);

        verify(oldSeven).close(OmokWebSocketHandler.REPLACED);
        assertThat(sentTo(newSeven)).contains("INVITE_SENT");
        handle(twelve, "INVITE_ACCEPT", 7L);

        WebSocketSession newestSeven = connectAgain(newSeven);
        handler.afterConnectionClosed(newSeven, OmokWebSocketHandler.REPLACED);
        assertThat(allSentTo(newestSeven)).last().asString().contains("RESUMED", "\"friendId\":12", "PLAYING");
    }

    @Test
    void 앞_연결을_끊다_실패해도_새_연결은_접속된다() throws Exception {
        WebSocketSession oldSeven = connect(7L);
        doThrow(new IOException("이미 끊김")).when(oldSeven).close(any());

        WebSocketSession newSeven = connectAgain(oldSeven);

        assertThat(omokSessionRepository.findByMemberId(7L)).contains(newSeven);
    }

    @Test
    void ping은_한_연결이_실패해도_나머지에_간다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);
        doThrow(new IOException("끊긴 연결")).when(seven).sendMessage(any());

        omokSocketSender.pingAll();

        verify(seven).sendMessage(any(PingMessage.class));
        verify(twelve).sendMessage(any(PingMessage.class));
    }
}
