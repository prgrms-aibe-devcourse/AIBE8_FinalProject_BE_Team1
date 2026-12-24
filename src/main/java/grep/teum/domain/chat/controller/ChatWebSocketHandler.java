package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final int SEND_TIME_LIMIT_MILLIS = 5_000;
    private static final int SEND_BUFFER_LIMIT_BYTES = 64 * 1024;

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final JsonMapper jsonMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(
                session.getId(),
                new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MILLIS, SEND_BUFFER_LIMIT_BYTES));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
    }

    public void broadcast(ChatMessageResponse message) {
        sendToAll(new TextMessage(jsonMapper.writeValueAsString(message)));
    }

    public void pingAll() {
        sendToAll(new PingMessage());
    }

    // 느린 연결 하나가 다른 연결과 메시지를 보낸 사람을 기다리게 하지 않도록 연결마다 따로 보낸다
    private void sendToAll(WebSocketMessage<?> message) {
        for (WebSocketSession session : sessions.values()) {
            Thread.startVirtualThread(() -> send(session, message));
        }
    }

    private void send(WebSocketSession session, WebSocketMessage<?> message) {
        try {
            session.sendMessage(message);
        } catch (Exception e) {
            log.warn("채팅 전송 실패로 연결을 닫습니다. 세션 ID : {}", session.getId(), e);
            close(session);
        }
    }

    private void close(WebSocketSession session) {
        sessions.remove(session.getId());
        try {
            session.close(CloseStatus.SESSION_NOT_RELIABLE);
        } catch (IOException e) {
            log.warn("채팅 연결을 닫지 못했습니다. 세션 ID : {}", session.getId(), e);
        }
    }
}
