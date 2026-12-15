package com.readme.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.socket.WebSocketHandler;

class OmokHandshakeInterceptorTest {

    private static final String SECRET = "omok-handshake-interceptor-test-secret-key-0123456789abcdef";
    private static final String OTHER_SECRET = "another-secret-key-that-the-server-does-not-know-0123456789";

    private final JwtProvider jwtProvider = new JwtProvider(SECRET, Duration.ofMinutes(15));
    private final OmokHandshakeInterceptor interceptor = new OmokHandshakeInterceptor(jwtProvider);

    private final MockHttpServletResponse servletResponse = new MockHttpServletResponse();
    private final Map<String, Object> attributes = new HashMap<>();

    // ===== 예외: 접속을 거절한다 =====

    @Test
    void 토큰이_없으면_401로_거절한다() throws Exception {
        boolean allowed = handshake(null);

        assertRejected(allowed);
    }

    @Test
    void 토큰_모양이_아니면_401로_거절한다() throws Exception {
        boolean allowed = handshake("abc");

        assertRejected(allowed);
    }

    @Test
    void 다른_키로_만든_토큰이면_401로_거절한다() throws Exception {
        // 서버 키를 모르는 사람이 직접 만든 토큰
        String forged = new JwtProvider(OTHER_SECRET, Duration.ofMinutes(15)).createAccessToken(7L, "USER");

        boolean allowed = handshake(forged);

        assertRejected(allowed);
    }

    @Test
    void 만료된_토큰이면_401로_거절한다() throws Exception {
        String expired = new JwtProvider(SECRET, Duration.ofSeconds(-1)).createAccessToken(7L, "USER");

        boolean allowed = handshake(expired);

        assertRejected(allowed);
    }

    // ===== 정상: 들여보내고 누구인지 적어 둔다 =====

    @Test
    void 맞는_토큰이면_들여보내고_연결에_memberId를_적는다() throws Exception {
        String token = jwtProvider.createAccessToken(7L, "USER");

        boolean allowed = handshake(token);

        assertThat(allowed).isTrue();
        assertThat(attributes).containsEntry("memberId", 7L);
        assertThat(servletResponse.getStatus()).isEqualTo(HttpStatus.OK.value());
    }

    // token이 null이면 ?token= 없이 접속한 것으로 본다
    private boolean handshake(String token) throws Exception {
        MockHttpServletRequest servletRequest = new MockHttpServletRequest("GET", "/ws");
        if (token != null) {
            servletRequest.setQueryString("token=" + token);
        }
        return interceptor.beforeHandshake(
                new ServletServerHttpRequest(servletRequest),
                new ServletServerHttpResponse(servletResponse),
                mock(WebSocketHandler.class),
                attributes);
    }

    private void assertRejected(boolean allowed) {
        assertThat(allowed).isFalse();
        assertThat(servletResponse.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(attributes).doesNotContainKey("memberId");
    }
}
