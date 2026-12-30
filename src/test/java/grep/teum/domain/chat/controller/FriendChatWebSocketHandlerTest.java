package grep.teum.domain.chat.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

class FriendChatWebSocketHandlerTest {

    private static final int WAIT_MILLIS = 2_000;
    private static final ChatRoomMessageResponse MESSAGE =
            new ChatRoomMessageResponse(1L, 1L, 1L, 2L, "소켓나", "안녕", false, LocalDateTime.of(2026, 12, 29, 15, 0));

    @Test
    void 토큰_유효_시간이_지난_연결은_ping을_보낼_때_닫는다() throws Exception {
        // given
        FriendChatWebSocketHandler handler = new FriendChatWebSocketHandler(new JsonMapper(), Duration.ZERO);
        WebSocketSession session = connect(handler);

        // when
        handler.pingAll();
        handler.sendToParticipants(MESSAGE);

        // then
        verify(session, timeout(WAIT_MILLIS)).close(any(CloseStatus.class));
        verify(session, after(300).never()).sendMessage(any());
    }

    @Test
    void 토큰_유효_시간이_남은_연결은_닫지_않고_ping을_보낸다() throws Exception {
        // given
        FriendChatWebSocketHandler handler = new FriendChatWebSocketHandler(new JsonMapper(), Duration.ofMinutes(15));
        WebSocketSession session = connect(handler);

        // when
        handler.pingAll();

        // then
        verify(session, timeout(WAIT_MILLIS)).sendMessage(any(PingMessage.class));
        verify(session, never()).close(any(CloseStatus.class));
    }

    private WebSocketSession connect(FriendChatWebSocketHandler handler) {
        WebSocketSession session = mock(WebSocketSession.class);
        given(session.getId()).willReturn("friend");
        given(session.isOpen()).willReturn(true);
        given(session.getAttributes()).willReturn(new HashMap<>(Map.of("memberId", 1L)));
        handler.afterConnectionEstablished(session);
        return session;
    }
}
