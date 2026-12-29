package grep.teum.domain.chat.config;

import grep.teum.domain.chat.controller.ChatWebSocketHandler;
import grep.teum.domain.chat.controller.FriendChatWebSocketHandler;
import grep.teum.global.security.OmokHandshakeInterceptor;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
public class ChatWebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatWebSocketHandler;
    private final FriendChatWebSocketHandler friendChatWebSocketHandler;
    private final OmokHandshakeInterceptor omokHandshakeInterceptor;
    private final List<String> allowedOrigins;

    public ChatWebSocketConfig(
            ChatWebSocketHandler chatWebSocketHandler,
            FriendChatWebSocketHandler friendChatWebSocketHandler,
            OmokHandshakeInterceptor omokHandshakeInterceptor,
            @Value("${teum.cors.allowed-origins}") List<String> allowedOrigins) {
        this.chatWebSocketHandler = chatWebSocketHandler;
        this.friendChatWebSocketHandler = friendChatWebSocketHandler;
        this.omokHandshakeInterceptor = omokHandshakeInterceptor;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatWebSocketHandler, "/api/public/chat/ws")
                .setAllowedOrigins(allowedOrigins.toArray(String[]::new));
        registry.addHandler(friendChatWebSocketHandler, "/api/chat/friends/ws")
                .addInterceptors(omokHandshakeInterceptor)
                .setAllowedOrigins(allowedOrigins.toArray(String[]::new));
    }
}
