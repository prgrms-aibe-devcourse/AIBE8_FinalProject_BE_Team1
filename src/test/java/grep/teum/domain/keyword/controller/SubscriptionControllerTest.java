package grep.teum.domain.keyword.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.keyword.entity.Keyword;
import grep.teum.domain.keyword.repository.KeywordRepository;
import grep.teum.domain.keyword.service.SubscriptionService;
import grep.teum.global.security.JwtProvider;
import java.util.Comparator;
import java.util.List;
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
class SubscriptionControllerTest {

    private static final Long MEMBER_ID = 990_101L;
    private static final int LIMIT = 10;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private KeywordRepository keywordRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String accessToken;

    @BeforeEach
    void setUp() {
        deleteTestRows();
        accessToken = jwtProvider.createAccessToken(MEMBER_ID, "USER");
    }

    @AfterEach
    void tearDown() {
        deleteTestRows();
    }

    @Test
    void 새로_구독하면_201_이미_구독했으면_200() throws Exception {
        subscribe("클로드")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.word").value("클로드"))
                .andExpect(jsonPath("$.keywordId").exists());

        subscribe("클로드").andExpect(status().isOk()).andExpect(jsonPath("$.word").value("클로드"));
    }

    @Test
    void 열_개를_넘기면_409() throws Exception {
        List<Keyword> keywords = keywordRepository.findAll().stream()
                .sorted(Comparator.comparing(Keyword::getId))
                .toList();
        keywords.subList(0, LIMIT)
                .forEach(keyword -> subscriptionService.subscribe(MEMBER_ID, keyword.getDisplayWord()));

        subscribe(keywords.get(LIMIT).getDisplayWord())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION"));
    }

    @Test
    void 숫자나_특수문자만으로_된_새_단어는_400과_이유() throws Exception {
        subscribe("2026!!")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("KEYWORD_LETTER_REQUIRED_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("특수문자나 숫자만으로 된 단어는 구독할 수 없습니다."));
    }

    @Test
    void 단어가_비었으면_400() throws Exception {
        subscribe("  ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.word").exists());
    }

    @Test
    void 공백을_빼고_20자를_넘는_새_단어는_400과_이유() throws Exception {
        subscribe("가".repeat(21))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("KEYWORD_LENGTH_INVALID_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("구독할 단어는 공백을 빼고 2~20자로 입력해 주세요."));
    }

    @Test
    void 단어가_26자면_400() throws Exception {
        subscribe("가".repeat(26))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.word").value("구독할 단어는 25자까지 입력해 주세요."));
    }

    @Test
    void 해제하면_204() throws Exception {
        Long keywordId = subscriptionService.subscribe(MEMBER_ID, "클로드").keywordId();

        mockMvc.perform(delete("/api/subscriptions/{keywordId}", keywordId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void 구독하지_않은_키워드를_해제해도_204() throws Exception {
        Long keywordId = keywordRepository
                .findByWord(Keyword.normalize("클로드"))
                .orElseThrow()
                .getId();

        mockMvc.perform(delete("/api/subscriptions/{keywordId}", keywordId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void 내_구독_목록은_한도와_구독한_키워드를_준다() throws Exception {
        subscriptionService.subscribe(MEMBER_ID, "클로드");

        mockMvc.perform(get("/api/subscriptions").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limit").value(LIMIT))
                .andExpect(jsonPath("$.subscriptions.length()").value(1))
                .andExpect(jsonPath("$.subscriptions[0].word").value("클로드"))
                .andExpect(jsonPath("$.subscriptions[0].category").value("AI"))
                .andExpect(jsonPath("$.subscriptions[0].userAdded").value(false));
    }

    @Test
    void 키워드_파일은_비로그인도_200() throws Exception {
        mockMvc.perform(get("/api/public/keywords"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("AI"))
                .andExpect(jsonPath("$[0].keywords[0].keywordId").exists())
                .andExpect(jsonPath("$[0].keywords[0].word").exists());
    }

    private ResultActions subscribe(String word) throws Exception {
        return mockMvc.perform(post("/api/subscriptions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"word": "%s"}
                        """.formatted(word)));
    }

    private void deleteTestRows() {
        jdbcTemplate.update("delete from subscription where member_id = ?", MEMBER_ID);
        jdbcTemplate.update("delete from subscription_count where member_id = ?", MEMBER_ID);
    }
}
