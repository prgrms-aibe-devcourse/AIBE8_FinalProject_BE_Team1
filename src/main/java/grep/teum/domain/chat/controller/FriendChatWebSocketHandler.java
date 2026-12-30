package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.ChatRoomMessageChangedEvent;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.json.JsonMapper;

@Component
public class FriendChatWebSocketHandler extends TextWebSocketHandler {

    private static final String EXPIRES_AT = "expiresAt";

    private final ChatSessions sessions = new ChatSessions();
    private final JsonMapper jsonMapper;
    private final Duration accessTokenExpiration;

    public FriendChatWebSocketHandler(
            JsonMapper jsonMapper, @Value("${teum.jwt.access-token-expiration}") Duration accessTokenExpiration) {
        this.jsonMapper = jsonMapper;
        this.accessTokenExpiration = accessTokenExpiration;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.getAttributes().put(EXPIRES_AT, Instant.now().plus(accessTokenExpiration));
        sessions.add(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
    }

    public void sendToParticipants(ChatRoomMessageResponse message) {
        send(Set.of(message.senderId(), message.receiverId()), message);
    }

    @TransactionalEventListener
    public void handle(ChatRoomMessageChangedEvent event) {
        send(event.memberIds(), event.message());
    }

    private void send(Set<Long> memberIds, ChatRoomMessageResponse message) {
        sessions.sendToMembers(memberIds, new TextMessage(jsonMapper.writeValueAsString(message)));
    }

    // 토큰은 연결할 때만 확인하므로, 비밀번호를 바꿔 로그아웃된 기기가 계속 받지 않게 토큰 유효 시간이 지나면 닫는다
    public void pingAll() {
        sessions.closeIf(this::isExpired);
        sessions.sendToAll(new PingMessage());
    }

    private boolean isExpired(WebSocketSession session) {
        Instant expiresAt = (Instant) session.getAttributes().get(EXPIRES_AT);
        return !Instant.now().isBefore(expiresAt);
    }
}
