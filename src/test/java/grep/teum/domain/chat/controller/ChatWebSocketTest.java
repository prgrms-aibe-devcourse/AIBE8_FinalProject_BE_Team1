package grep.teum.domain.chat.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import grep.teum.domain.chat.service.ChatMessageService;
import grep.teum.global.security.JwtProvider;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class ChatWebSocketTest {

    private static final Long MEMBER_ID = 990_369L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private ChatMessageService chatMessageService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${local.server.port}")
    private int port;

    @Value("${teum.cors.allowed-origins}")
    private String allowedOrigin;

    private final List<WebSocketSession> sessions = new ArrayList<>();

    @AfterEach
    void closeSessionsAndDeleteTestData() throws Exception {
        for (WebSocketSession session : sessions) {
            session.close();
        }
        jdbcTemplate.update("DELETE FROM chat_message WHERE member_id = ?", MEMBER_ID);
        jdbcTemplate.update("DELETE FROM chat_nickname WHERE member_id = ?", MEMBER_ID);
        jdbcTemplate.update("DELETE FROM chat_sanction WHERE member_id = ?", MEMBER_ID);
    }

    @Test
    void 비로그인_연결_두_개가_새_메시지를_받고_mine은_false이고_회원_번호는_없다() throws Exception {
        // given
        BlockingQueue<String> first = connect(allowedOrigin);
        BlockingQueue<String> second = connect(allowedOrigin);

        // when
        String response = sendMessage("안녕하세요")
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        Map<String, Object> saved = JsonPath.read(response, "$");
        saved.put("mine", false);
        for (BlockingQueue<String> received : List.of(first, second)) {
            String message = received.poll(3, TimeUnit.SECONDS);
            assertThat(message).isNotNull();
            assertThat(JsonPath.<Map<String, Object>>read(message, "$"))
                    .isEqualTo(saved)
                    .containsEntry("content", "안녕하세요")
                    .doesNotContainKey("memberId");
        }
    }

    @Test
    void 도배로_거절된_메시지는_전달하지_않는다() throws Exception {
        // given
        BlockingQueue<String> received = connect(allowedOrigin);
        for (int i = 0; i < 5; i++) {
            sendMessage("허용").andExpect(status().isCreated());
            assertThat(received.poll(3, TimeUnit.SECONDS)).contains("허용");
        }

        // when
        sendMessage("거절").andExpect(status().isTooManyRequests());

        // then
        assertThat(received.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void 가려진_메시지는_보고_있던_사람에게도_전달된다() throws Exception {
        // given
        BlockingQueue<String> received = connect(allowedOrigin);
        sendMessage("가릴 메시지").andExpect(status().isCreated());
        Integer id = JsonPath.read(received.poll(3, TimeUnit.SECONDS), "$.id");

        // when
        chatMessageService.changeHidden(id.longValue(), true);

        // then
        assertThat(JsonPath.<Map<String, Object>>read(received.poll(3, TimeUnit.SECONDS), "$"))
                .containsEntry("id", id)
                .containsEntry("hidden", true)
                .containsEntry("content", "가려진 메시지입니다");
    }

    @Test
    void 허용하지_않은_주소에서_연결하면_403() {
        // when & then
        assertThatThrownBy(() -> connect("https://other.example.com")).hasStackTraceContaining("403");
    }

    private BlockingQueue<String> connect(String origin) throws Exception {
        BlockingQueue<String> received = new LinkedBlockingQueue<>();
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.setOrigin(origin);
        TextWebSocketHandler client = new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession session, TextMessage message) {
                received.add(message.getPayload());
            }
        };
        sessions.add(new StandardWebSocketClient()
                .execute(client, headers, URI.create("ws://localhost:" + port + "/api/public/chat/ws"))
                .get(5, TimeUnit.SECONDS));
        return received;
    }

    private ResultActions sendMessage(String content) throws Exception {
        return mockMvc.perform(post("/api/chat/messages")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID, "USER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + content + "\"}"));
    }
}
