package grep.teum.domain.chat.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.security.JwtProvider;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
class FriendChatWebSocketTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private FriendService friendService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${local.server.port}")
    private int port;

    @Value("${teum.cors.allowed-origins}")
    private String allowedOrigin;

    private final List<WebSocketSession> sessions = new ArrayList<>();
    private Member me;
    private Member friend;
    private Member stranger;

    @BeforeEach
    void setUp() {
        me = saveMember("friend-ws-me@test.com", "소켓나", "FRIENDWS01");
        friend = saveMember("friend-ws-friend@test.com", "소켓친구", "FRIENDWS02");
        stranger = saveMember("friend-ws-stranger@test.com", "소켓남", "FRIENDWS03");
        friendService.createFriend(me.getId(), friend.getFriendCode());
    }

    @AfterEach
    void closeSessionsAndDeleteTestData() throws Exception {
        for (WebSocketSession session : sessions) {
            session.close();
        }
        List<Long> memberIds = List.of(me.getId(), friend.getId(), stranger.getId());
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM chat_room_message WHERE sender_id = ?", id));
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM chat_room WHERE low_member_id = ?", id));
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM friend WHERE low_member_id = ?", id));
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM member WHERE id = ?", id));
    }

    @Test
    void 두_회원의_모든_연결이_새_메시지를_받고_다른_회원은_받지_않는다() throws Exception {
        // given
        List<BlockingQueue<String>> participants = List.of(connect(me), connect(me), connect(friend), connect(friend));
        BlockingQueue<String> strangerReceived = connect(stranger);

        // when
        String response = sendMessage(me, friend, "안녕")
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        Map<String, Object> saved = JsonPath.read(response, "$");
        for (BlockingQueue<String> received : participants) {
            String message = received.poll(3, TimeUnit.SECONDS);
            assertThat(message).isNotNull();
            assertThat(JsonPath.<Map<String, Object>>read(message, "$")).isEqualTo(saved);
        }
        assertThat(strangerReceived.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void 친구가_아니라서_거절된_메시지는_전달하지_않는다() throws Exception {
        // given
        BlockingQueue<String> received = connect(me);

        // when
        sendMessage(stranger, me, "거절").andExpect(status().isForbidden());

        // then
        assertThat(received.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void 토큰이_없거나_틀리면_401로_거절한다() {
        // when & then
        assertThatThrownBy(() -> connect("")).hasStackTraceContaining("401");
        assertThatThrownBy(() -> connect("?token=wrong")).hasStackTraceContaining("401");
    }

    private Member saveMember(String email, String nickname, String friendCode) {
        return memberRepository.save(Member.createByEmail(email, "pw", nickname, friendCode));
    }

    private BlockingQueue<String> connect(Member member) throws Exception {
        return connect("?token=" + jwtProvider.createAccessToken(member.getId(), "USER"));
    }

    private BlockingQueue<String> connect(String query) throws Exception {
        BlockingQueue<String> received = new LinkedBlockingQueue<>();
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.setOrigin(allowedOrigin);
        TextWebSocketHandler client = new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession session, TextMessage message) {
                received.add(message.getPayload());
            }
        };
        sessions.add(new StandardWebSocketClient()
                .execute(client, headers, URI.create("ws://localhost:" + port + "/api/chat/friends/ws" + query))
                .get(5, TimeUnit.SECONDS));
        return received;
    }

    private ResultActions sendMessage(Member sender, Member receiver, String content) throws Exception {
        return mockMvc.perform(post("/api/chat/friends/{memberId}/messages", receiver.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(sender.getId(), "USER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + content + "\"}"));
    }
}
