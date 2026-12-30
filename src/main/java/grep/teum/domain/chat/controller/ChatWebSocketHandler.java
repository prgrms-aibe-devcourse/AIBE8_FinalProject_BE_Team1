package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.ChatMessageChangedEvent;
import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final ChatSessions sessions = new ChatSessions();
    private final JsonMapper jsonMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
    }

    @TransactionalEventListener
    public void handle(ChatMessageChangedEvent event) {
        broadcast(event.message());
    }

    // 모두에게 같은 내용을 보내므로 보낸 회원 기준의 mine은 지운다
    public void broadcast(ChatMessageResponse message) {
        sessions.sendToAll(new TextMessage(jsonMapper.writeValueAsString(message.withoutMine())));
    }

    public void pingAll() {
        sessions.sendToAll(new PingMessage());
    }
}
