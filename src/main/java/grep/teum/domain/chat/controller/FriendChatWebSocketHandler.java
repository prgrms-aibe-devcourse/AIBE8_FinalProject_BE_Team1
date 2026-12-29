package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class FriendChatWebSocketHandler extends TextWebSocketHandler {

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

    public void sendToParticipants(ChatRoomMessageResponse message) {
        sessions.sendToMembers(
                Set.of(message.senderId(), message.receiverId()),
                new TextMessage(jsonMapper.writeValueAsString(message)));
    }
}
