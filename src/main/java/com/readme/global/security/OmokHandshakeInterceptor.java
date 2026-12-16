package com.readme.global.security;

import io.jsonwebtoken.JwtException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 오목 대전 WebSocket 문지기. WebSocket으로 바뀌기 직전에 주소의 ?token=(Access 토큰)을 확인한다.
 * 맞으면 연결 메모장(attributes)에 memberId를 적고, 틀리거나 없으면 401로 접속을 거절한다.
 * 브라우저 WebSocket은 헤더를 못 붙여서 JwtAuthenticationFilter 대신 여기서 확인한다.
 */
@Component
@RequiredArgsConstructor
public class OmokHandshakeInterceptor implements HandshakeInterceptor {

    private final JwtProvider jwtProvider;

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes)
            throws Exception {

        // 주소에서 token 꺼내기
        String token = UriComponentsBuilder.fromUri(request.getURI())
                .build()
                .getQueryParams()
                .getFirst("token");

        // 토큰 확인
        try {
            LoginMember loginMember = jwtProvider.parseAccessToken(token);
            attributes.put("memberId", loginMember.memberId());
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Exception exception) {
        // 접속 뒤에 할 일은 없다. 확인은 beforeHandshake에서 끝난다
    }
}
