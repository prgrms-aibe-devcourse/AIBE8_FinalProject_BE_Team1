package grep.teum.domain.chat.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.security.JwtProvider;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class ChatRoomControllerTest {

    private static final String URL = "/api/chat/friends/{memberId}/messages";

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

    private Member me;
    private Member friend;
    private Member stranger;

    @BeforeEach
    void setUp() {
        me = saveMember("chat-room-me@test.com", "일대일나", "CHATROOM01");
        friend = saveMember("chat-room-friend@test.com", "일대일친구", "CHATROOM02");
        stranger = saveMember("chat-room-stranger@test.com", "일대일남", "CHATROOM03");
        friendService.createFriend(me.getId(), friend.getFriendCode());
    }

    // 동시에 보내는 테스트가 다른 스레드에서 커밋해서 롤백으로 지워지지 않는다
    @AfterEach
    void deleteTestData() {
        List<Long> memberIds = List.of(me.getId(), friend.getId(), stranger.getId());
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM chat_room_message WHERE sender_id = ?", id));
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM chat_room WHERE low_member_id = ?", id));
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM friend WHERE low_member_id = ?", id));
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM member WHERE id = ?", id));
    }

    @Test
    void 친구에게_보낸_메시지를_저장하고_보낸_회원_번호와_닉네임을_준다() throws Exception {
        // when
        ResultActions result = sendMessage(me, friend, "안녕");

        // then
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderId").value(me.getId()))
                .andExpect(jsonPath("$.nickname").value("일대일나"))
                .andExpect(jsonPath("$.content").value("안녕"));
        assertThat(countMessages()).isEqualTo(1);
    }

    @Test
    void 로그인하지_않고_보내면_401() throws Exception {
        // when
        ResultActions result = mockMvc.perform(post(URL, friend.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"안녕\"}"));

        // then
        result.andExpect(status().isUnauthorized());
    }

    @Test
    void 친구가_아닌_회원에게_보내면_403이고_저장하지_않는다() throws Exception {
        // when
        ResultActions result = sendMessage(me, stranger, "안녕");

        // then
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_FRIEND_EXCEPTION"));
        assertThat(countRooms()).isZero();
        assertThat(countMessages()).isZero();
    }

    @Test
    void 탈퇴한_친구에게_보내면_404이고_저장하지_않는다() throws Exception {
        // given
        friend.withdraw(LocalDateTime.now());
        memberRepository.save(friend);

        // when
        ResultActions result = sendMessage(me, friend, "안녕");

        // then
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND_EXCEPTION"));
        assertThat(countRooms()).isZero();
        assertThat(countMessages()).isZero();
    }

    @Test
    void 공백만_있는_메시지는_400() throws Exception {
        // when
        ResultActions result = sendMessage(me, friend, "   ");

        // then
        result.andExpect(status().isBadRequest());
    }

    @Test
    void 두_사람이_동시에_첫_메시지를_보내도_대화방은_하나다() throws Exception {
        // given
        List<Callable<Integer>> requests = List.of(
                () -> sendMessage(me, friend, "내가 먼저").andReturn().getResponse().getStatus(),
                () -> sendMessage(friend, me, "내가 먼저").andReturn().getResponse().getStatus());

        // when
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            for (Future<Integer> future : executor.invokeAll(requests)) {
                statuses.add(future.get());
            }
        }

        // then
        assertThat(statuses).containsExactly(201, 201);
        assertThat(countRooms()).isEqualTo(1);
        assertThat(countMessages()).isEqualTo(2);
    }

    private Member saveMember(String email, String nickname, String friendCode) {
        return memberRepository.save(Member.createByEmail(email, "pw", nickname, friendCode));
    }

    private ResultActions sendMessage(Member sender, Member receiver, String content) throws Exception {
        String accessToken = jwtProvider.createAccessToken(sender.getId(), "USER");
        return mockMvc.perform(post(URL, receiver.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + content + "\"}"));
    }

    private int countRooms() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_room WHERE low_member_id IN (?, ?, ?)",
                Integer.class,
                me.getId(),
                friend.getId(),
                stranger.getId());
    }

    private int countMessages() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_room_message WHERE sender_id IN (?, ?, ?)",
                Integer.class,
                me.getId(),
                friend.getId(),
                stranger.getId());
    }
}
