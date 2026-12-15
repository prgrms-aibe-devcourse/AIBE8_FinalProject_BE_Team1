package com.readme.global.config;

import com.readme.domain.game.omok.controller.OmokWebSocketHandler;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * 순수 WebSocket을 켜고 /ws를 오목 대전 핸들러에 연결한다.
 * 브라우저는 접속할 때 출발 주소(Origin)를 보내므로 CORS와 같은 프론트 주소만 받는다.
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final OmokWebSocketHandler omokWebSocketHandler;
    private final List<String> allowedOrigins;

    public WebSocketConfig(
            OmokWebSocketHandler omokWebSocketHandler,
            @Value("${readme.cors.allowed-origins}") List<String> allowedOrigins) {
        this.omokWebSocketHandler = omokWebSocketHandler;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(omokWebSocketHandler, "/ws").setAllowedOrigins(allowedOrigins.toArray(String[]::new));
    }
}
