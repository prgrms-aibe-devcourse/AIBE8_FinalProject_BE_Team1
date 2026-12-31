package grep.teum.domain.chat.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import grep.teum.domain.chat.entity.ChatMessage;
import grep.teum.domain.chat.repository.ChatMessageRepository;
import grep.teum.global.security.JwtProvider;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class ChatControllerTest {

    private static final Long MEMBER_ID = 990_349L;
    private static final Long OTHER_MEMBER_ID = 990_350L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // 익명 이름은 별도 트랜잭션에서 커밋되어 롤백으로 지워지지 않는다
    @AfterEach
    void deleteTestData() {
        jdbcTemplate.update("DELETE FROM chat_message WHERE member_id IN (?, ?)", MEMBER_ID, OTHER_MEMBER_ID);
        jdbcTemplate.update("DELETE FROM chat_nickname WHERE member_id IN (?, ?)", MEMBER_ID, OTHER_MEMBER_ID);
        jdbcTemplate.update("DELETE FROM chat_sanction WHERE member_id IN (?, ?)", MEMBER_ID, OTHER_MEMBER_ID);
    }

    @Test
    void 보낸_글이_비로그인_조회에_나오고_회원_번호는_없다() throws Exception {
        // given
        sendMessage("안녕하세요").andExpect(status().isCreated());

        // when
        ResultActions result = mockMvc.perform(get("/api/public/chat/messages"));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items[-1].content").value("안녕하세요"))
                .andExpect(jsonPath("$.items[-1].nickname").isNotEmpty())
                .andExpect(jsonPath("$.items[-1].memberId").doesNotExist());
    }

    @Test
    void 익명_이름이_달라도_내가_쓴_글만_mine이_true이다() throws Exception {
        // given
        chatMessageRepository.save(new ChatMessage(MEMBER_ID, "어제의 자바", "어제 쓴 글"));
        chatMessageRepository.save(new ChatMessage(OTHER_MEMBER_ID, "배고픈 자바", "남이 쓴 글"));
        ResultActions sent = sendMessage("오늘 쓴 글");

        // when
        ResultActions result = mockMvc.perform(get("/api/public/chat/messages")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID, "USER")));

        // then
        sent.andExpect(jsonPath("$.mine").value(true));
        result.andExpect(jsonPath("$.items[-3].mine").value(true))
                .andExpect(jsonPath("$.items[-2].mine").value(false))
                .andExpect(jsonPath("$.items[-1].mine").value(true));
    }

    @Test
    void 로그인하지_않고_조회하면_mine이_false이다() throws Exception {
        // given
        saveMessages(MEMBER_ID, 1);

        // when
        ResultActions result = mockMvc.perform(get("/api/public/chat/messages"));

        // then
        result.andExpect(jsonPath("$.items[-1].mine").value(false));
    }

    @Test
    void 욕설은_별표로_저장되어_응답과_조회에_똑같이_나온다() throws Exception {
        // when
        ResultActions sent = sendMessage("야 씨1발 뭐해");
        ResultActions found = mockMvc.perform(get("/api/public/chat/messages"));

        // then
        sent.andExpect(status().isCreated()).andExpect(jsonPath("$.content").value("야 *** 뭐해"));
        found.andExpect(jsonPath("$.items[-1].content").value("야 *** 뭐해"));
    }

    @Test
    void 로그인하지_않고_글을_보내면_401() throws Exception {
        // when
        ResultActions result = mockMvc.perform(post("/api/chat/messages")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"안녕하세요\"}"));

        // then
        result.andExpect(status().isUnauthorized());
    }

    @Test
    void 글이_51개면_최신_50개를_오래된_순으로_준다() throws Exception {
        // given
        saveMessages(MEMBER_ID, 51);

        // when
        ResultActions result = mockMvc.perform(get("/api/public/chat/messages"));

        // then
        result.andExpect(jsonPath("$.items.length()").value(50))
                .andExpect(jsonPath("$.items[0].content").value("글 2"))
                .andExpect(jsonPath("$.items[49].content").value("글 51"))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    void 커서를_주면_그보다_오래된_글을_준다() throws Exception {
        // given
        saveMessages(MEMBER_ID, 51);
        String firstPage = mockMvc.perform(get("/api/public/chat/messages"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String cursor = JsonPath.read(firstPage, "$.nextCursor");

        // when
        ResultActions result = mockMvc.perform(get("/api/public/chat/messages").param("cursor", cursor));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items[-1].content").value("글 1"));
    }

    @Test
    void 이모지_300개는_보낼_수_있다() throws Exception {
        // when
        ResultActions result = sendMessage("😀".repeat(300));

        // then
        result.andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 301})
    void 공백만_있거나_300자를_넘는_글은_400(int length) throws Exception {
        // given
        String content = length == 0 ? "   " : "가".repeat(length);

        // when
        ResultActions result = sendMessage(content);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.content").isNotEmpty());
    }

    @Test
    void 오초_안에_여섯_번째_글은_429이고_저장하지_않는다() throws Exception {
        // given
        saveMessages(MEMBER_ID, 5);

        // when
        ResultActions result = sendMessage("여섯 번째 글");

        // then
        result.andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("CHAT_MESSAGE_TOO_FREQUENT_EXCEPTION"));
        assertThat(chatMessageRepository.countByMemberIdAndCreatedAtAfter(
                        MEMBER_ID, LocalDateTime.now().minusMinutes(1)))
                .isEqualTo(5);
    }

    @Test
    void 다섯_개를_쓰고_오초가_지나면_다시_보낼_수_있다() throws Exception {
        // given
        saveMessages(MEMBER_ID, 5);
        jdbcTemplate.update(
                "UPDATE chat_message SET created_at = ? WHERE member_id = ?",
                LocalDateTime.now().minusSeconds(6),
                MEMBER_ID);

        // when
        ResultActions result = sendMessage("다시 쓴 글");

        // then
        result.andExpect(status().isCreated());
    }

    @Test
    void 동시에_여덟_개를_보내도_다섯_개만_저장한다() throws Exception {
        // given
        List<Callable<Integer>> requests = Collections.nCopies(
                8, () -> sendMessage("동시에 보낸 글").andReturn().getResponse().getStatus());

        // when
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> future : executor.invokeAll(requests)) {
                statuses.add(future.get());
            }
        }

        // then
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(5);
        assertThat(statuses).filteredOn(status -> status == 429).hasSize(3);
    }

    @Test
    void 다음_날_이름이_바뀌어도_지난_글의_이름은_그대로다() throws Exception {
        // given
        sendMessage("어제 글");
        String yesterdayNickname = findNickname("어제 글");
        jdbcTemplate.update(
                "UPDATE chat_nickname SET nickname_date = nickname_date - INTERVAL 1 DAY, nickname = '어제 이름' WHERE member_id = ?",
                MEMBER_ID);

        // when
        sendMessage("오늘 글");

        // then
        assertThat(findNickname("어제 글")).isEqualTo(yesterdayNickname);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM chat_nickname WHERE member_id = ?", Integer.class, MEMBER_ID))
                .isEqualTo(2);
    }

    @Test
    void 다른_회원이_다섯_개를_써도_나는_보낼_수_있다() throws Exception {
        // given
        saveMessages(OTHER_MEMBER_ID, 5);

        // when
        ResultActions result = sendMessage("내 첫 글");

        // then
        result.andExpect(status().isCreated());
    }

    @Test
    void 글을_보내기_전에_조회한_이름이_보낸_글의_이름과_같다() throws Exception {
        // given
        String myNickname = JsonPath.read(getMyNickname().getContentAsString(), "$.nickname");

        // when
        sendMessage("오늘 첫 글");

        // then
        assertThat(findNickname("오늘 첫 글")).isEqualTo(myNickname);
    }

    @Test
    void 이름이_없는_회원이_DB_연결_수보다_많이_동시에_조회해도_같은_이름을_준다() throws Exception {
        // given
        List<Callable<MockHttpServletResponse>> requests = Collections.nCopies(30, this::getMyNickname);

        // when
        List<Integer> statuses = new ArrayList<>();
        Set<String> bodies = new HashSet<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(30)) {
            for (Future<MockHttpServletResponse> future : executor.invokeAll(requests)) {
                statuses.add(future.get().getStatus());
                bodies.add(future.get().getContentAsString());
            }
        }

        // then
        assertThat(statuses).containsOnly(200);
        assertThat(bodies).hasSize(1);
    }

    @Test
    void 로그인하지_않고_내_이름을_조회하면_401() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/api/chat/nicknames/me"));

        // then
        result.andExpect(status().isUnauthorized());
    }

    @Test
    void 채팅이_금지되면_403과_풀리는_시각을_주고_내_제재에서도_보인다() throws Exception {
        // given
        for (long messageId = -2; messageId < 0; messageId++) {
            jdbcTemplate.update(
                    "INSERT INTO chat_sanction (member_id, target_type, target_id, created_at, updated_at) VALUES (?, 'CHAT_MESSAGE', ?, NOW(6), NOW(6))",
                    MEMBER_ID,
                    messageId);
        }

        // when
        ResultActions sent = sendMessage("안녕하세요");
        ResultActions sanction = mockMvc.perform(get("/api/chat/sanctions/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID, "USER")));

        // then
        sent.andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CHAT_SUSPENDED_EXCEPTION"))
                .andExpect(jsonPath("$.errors.suspendedUntil").isNotEmpty());
        sanction.andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("THREE_DAYS"))
                .andExpect(jsonPath("$.suspendedUntil").isNotEmpty());
    }

    private MockHttpServletResponse getMyNickname() throws Exception {
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "USER");
        return mockMvc.perform(get("/api/chat/nicknames/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andReturn()
                .getResponse();
    }

    private ResultActions sendMessage(String content) throws Exception {
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "USER");
        return mockMvc.perform(post("/api/chat/messages")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + content + "\"}"));
    }

    private String findNickname(String content) {
        return jdbcTemplate.queryForObject(
                "SELECT nickname FROM chat_message WHERE member_id = ? AND content = ?",
                String.class,
                MEMBER_ID,
                content);
    }

    private void saveMessages(Long memberId, int count) {
        for (int number = 1; number <= count; number++) {
            chatMessageRepository.save(new ChatMessage(memberId, "배고픈 자바", "글 " + number));
        }
    }
}
