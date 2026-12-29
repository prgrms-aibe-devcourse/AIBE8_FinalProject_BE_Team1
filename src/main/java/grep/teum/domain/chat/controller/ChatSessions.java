package grep.teum.domain.chat.controller;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

@Slf4j
class ChatSessions {

    private static final int SEND_TIME_LIMIT_MILLIS = 5_000;
    private static final int SEND_BUFFER_LIMIT_BYTES = 64 * 1024;

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    void add(WebSocketSession session) {
        sessions.put(
                session.getId(),
                new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MILLIS, SEND_BUFFER_LIMIT_BYTES));
    }

    void remove(WebSocketSession session) {
        sessions.remove(session.getId());
    }

    void sendToAll(WebSocketMessage<?> message) {
        sessions.values().forEach(session -> startSending(session, message));
    }

    void sendToMembers(Set<Long> memberIds, WebSocketMessage<?> message) {
        sessions.values().stream()
                .filter(session -> memberIds.contains(session.getAttributes().get("memberId")))
                .forEach(session -> startSending(session, message));
    }

    void closeIf(Predicate<WebSocketSession> condition) {
        sessions.values().stream().filter(condition).forEach(session -> {
            remove(session);
            Thread.startVirtualThread(() -> close(session, CloseStatus.POLICY_VIOLATION));
        });
    }

    // 느린 연결 하나가 다른 연결과 메시지를 보낸 사람을 기다리게 하지 않도록 연결마다 따로 보낸다
    private void startSending(WebSocketSession session, WebSocketMessage<?> message) {
        Thread.startVirtualThread(() -> send(session, message));
    }

    private void send(WebSocketSession session, WebSocketMessage<?> message) {
        try {
            session.sendMessage(message);
        } catch (Exception e) {
            log.warn("채팅 전송 실패로 연결을 닫습니다. 세션 ID : {}", session.getId(), e);
            remove(session);
            close(session, CloseStatus.SESSION_NOT_RELIABLE);
        }
    }

    private void close(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException e) {
            log.warn("채팅 연결을 닫지 못했습니다. 세션 ID : {}", session.getId(), e);
        }
    }
}
