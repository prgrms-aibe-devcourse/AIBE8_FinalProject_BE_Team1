package grep.teum.domain.chat.controller;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

class ChatWebSocketHandlerTest {

    private static final int WAIT_MILLIS = 2_000;
    private static final ChatMessageResponse MESSAGE =
            new ChatMessageResponse(1L, "쓸쓸한 자바", "안녕하세요", false, false, LocalDateTime.of(2026, 12, 24, 15, 0));

    private final ChatWebSocketHandler handler = new ChatWebSocketHandler(new JsonMapper());

    @Test
    void 한_연결의_전송이_실패해도_나머지는_받고_실패한_연결은_닫는다() throws Exception {
        // given
        WebSocketSession broken = connect("broken");
        WebSocketSession healthy = connect("healthy");
        willThrow(new IOException("끊긴 연결")).given(broken).sendMessage(any());

        // when
        handler.broadcast(MESSAGE);

        // then
        verify(healthy, timeout(WAIT_MILLIS)).sendMessage(any(TextMessage.class));
        verify(broken, timeout(WAIT_MILLIS)).close(any(CloseStatus.class));
    }

    @Test
    void 한_연결의_전송이_막혀도_보내기는_바로_끝나고_나머지는_받는다() throws Exception {
        // given
        CountDownLatch release = new CountDownLatch(1);
        WebSocketSession blocked = connect("blocked");
        WebSocketSession healthy = connect("healthy");
        willAnswer(invocation -> {
                    release.await();
                    return null;
                })
                .given(blocked)
                .sendMessage(any());

        try {
            // when
            assertTimeoutPreemptively(Duration.ofMillis(WAIT_MILLIS), () -> handler.broadcast(MESSAGE));

            // then
            verify(healthy, timeout(WAIT_MILLIS)).sendMessage(any(TextMessage.class));
        } finally {
            release.countDown();
        }
    }

    private WebSocketSession connect(String id) {
        WebSocketSession session = mock(WebSocketSession.class);
        given(session.getId()).willReturn(id);
        given(session.isOpen()).willReturn(true);
        handler.afterConnectionEstablished(session);
        return session;
    }
}
