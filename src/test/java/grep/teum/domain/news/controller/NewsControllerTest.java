package grep.teum.domain.news.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.news.dto.newsdata.NewsDataCategoryResult;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsDataSkipReason;
import grep.teum.domain.news.enums.NewsDataStopReason;
import grep.teum.domain.news.service.newsdata.NewsDataCollectDetailService;
import grep.teum.global.security.JwtProvider;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NewsControllerTest {

    private static final Long MEMBER_ID = 990_252L;
    private static final Long KEYWORD_ID = 990_901L;
    private static final Long COLLECT_LOG_ID = 990_355_000L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private NewsDataCollectDetailService newsDataCollectDetailService;

    @Test
    void 로그인하지_않아도_기사_목록을_받는다() throws Exception {
        mockMvc.perform(get("/api/public/news").param("category", "AI").param("block", "NEWS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.hasNext").isBoolean());
    }

    @ParameterizedTest
    @CsvSource({"GAME, NEWS", "AI, ARCHIVE"})
    void 카테고리나_블록이_enum에_없으면_400(String category, String block) throws Exception {
        mockMvc.perform(get("/api/public/news").param("category", category).param("block", block))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TYPE_EXCEPTION"));
    }

    @Test
    void 카테고리가_빠지면_400() throws Exception {
        mockMvc.perform(get("/api/public/news").param("block", "NEWS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"));
    }

    @Test
    void 블록이_빠지면_400() throws Exception {
        mockMvc.perform(get("/api/public/news").param("category", "AI"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"));
    }

    @Test
    void 커서를_해석할_수_없으면_400() throws Exception {
        mockMvc.perform(get("/api/public/news")
                        .param("category", "AI")
                        .param("block", "NEWS")
                        .param("cursor", "@@broken@@"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NEWS_INVALID_CURSOR_EXCEPTION"));
    }

    @Test
    void 로그인하지_않아도_카테고리_파일_목록을_받는다() throws Exception {
        mockMvc.perform(get("/api/public/news/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].category").value("AI"))
                .andExpect(jsonPath("$[0].name").value("AI"))
                .andExpect(jsonPath("$[0].fileName").value("ai"))
                .andExpect(jsonPath("$[?(@.category == 'DEV')].name").value("개발/기술"));
    }

    @Test
    void 로그인하지_않으면_구독한_키워드_블록은_401() throws Exception {
        mockMvc.perform(get("/api/news/subscriptions/blocks")).andExpect(status().isUnauthorized());
    }

    @Test
    void 로그인하지_않으면_키워드별_기사_목록은_401() throws Exception {
        mockMvc.perform(get("/api/news/subscriptions/{keywordId}/articles", KEYWORD_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 로그인하면_구독한_키워드_블록을_배열로_받는다() throws Exception {
        mockMvc.perform(get("/api/news/subscriptions/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void 구독하지_않은_키워드의_기사_목록은_404() throws Exception {
        mockMvc.perform(get("/api/news/subscriptions/{keywordId}/articles", KEYWORD_ID)
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_NOT_FOUND_EXCEPTION"));
    }

    @Test
    void 키워드별_기사_목록의_커서를_해석할_수_없으면_400() throws Exception {
        mockMvc.perform(get("/api/news/subscriptions/{keywordId}/articles", KEYWORD_ID)
                        .param("cursor", "@@broken@@")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NEWS_INVALID_CURSOR_EXCEPTION"));
    }

    @Test
    void 관리자가_카테고리별_수집_기록을_조회하면_200과_최근_기록을_준다() throws Exception {
        newsDataCollectDetailService.record(
                COLLECT_LOG_ID,
                new NewsDataCategoryResult(
                        Category.AI,
                        3,
                        20,
                        15,
                        NewsDataStopReason.REACHED_SAVED,
                        Map.of(NewsDataSkipReason.ALREADY_SAVED, 4, NewsDataSkipReason.NO_SUMMARY, 1)));

        mockMvc.perform(get("/api/admin/news/collect-details").header(HttpHeaders.AUTHORIZATION, bearer("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].collectLogId").value(COLLECT_LOG_ID))
                .andExpect(jsonPath("$[0].category").value("AI"))
                .andExpect(jsonPath("$[0].fetchedCount").value(20))
                .andExpect(jsonPath("$[0].savedCount").value(15))
                .andExpect(jsonPath("$[0].duplicateCount").value(4))
                .andExpect(jsonPath("$[0].skippedCount").value(1))
                .andExpect(jsonPath("$[0].usedCredits").value(3))
                .andExpect(jsonPath("$[0].stopReason").value("REACHED_SAVED"))
                .andExpect(jsonPath("$[0].createdAt").isNotEmpty());
    }

    @Test
    void 일반_회원이_카테고리별_수집_기록을_조회하면_403() throws Exception {
        mockMvc.perform(get("/api/admin/news/collect-details").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_EXCEPTION"));
    }

    @Test
    void 로그인하지_않으면_카테고리별_수집_기록은_401() throws Exception {
        mockMvc.perform(get("/api/admin/news/collect-details"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED_EXCEPTION"));
    }

    private String bearer() {
        return bearer("USER");
    }

    private String bearer(String role) {
        return "Bearer " + jwtProvider.createAccessToken(MEMBER_ID, role);
    }
}
