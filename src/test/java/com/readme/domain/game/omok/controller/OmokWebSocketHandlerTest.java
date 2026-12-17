package com.readme.domain.game.omok.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.readme.domain.game.omok.repository.OmokGameRepository;
import com.readme.domain.game.omok.repository.OmokMatchRepository;
import com.readme.domain.game.omok.repository.OmokSessionRepository;
import com.readme.domain.game.omok.service.OmokMatchService;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

class OmokWebSocketHandlerTest {

    private static final TextMessage MATCH = new TextMessage("{\"type\":\"MATCH\"}");

    private final OmokSessionRepository omokSessionRepository = new OmokSessionRepository();
    private final OmokGameRepository omokGameRepository = new OmokGameRepository();
    private final OmokMatchRepository omokMatchRepository = new OmokMatchRepository();
    private final OmokMatchService omokMatchService = new OmokMatchService(omokGameRepository, omokMatchRepository);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final OmokWebSocketHandler handler =
            new OmokWebSocketHandler(omokSessionRepository, omokMatchService, jsonMapper);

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
    void 두_명이_누르면_먼저_누른_사람은_흑_나중_사람은_백으로_MATCHED를_받는다() throws Exception {
        WebSocketSession seven = connect(7L);
        WebSocketSession twelve = connect(12L);

        handler.handleTextMessage(seven, MATCH);
        handler.handleTextMessage(twelve, MATCH);

        String gameId = omokGameRepository.findGameIdByMemberId(7L).orElseThrow();
        assertThat(sentTo(seven)).isEqualTo("{\"type\":\"MATCHED\",\"gameId\":\"" + gameId + "\",\"stone\":\"BLACK\"}");
        assertThat(sentTo(twelve))
                .isEqualTo("{\"type\":\"MATCHED\",\"gameId\":\"" + gameId + "\",\"stone\":\"WHITE\"}");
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
}
