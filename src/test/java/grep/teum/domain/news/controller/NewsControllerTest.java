package grep.teum.domain.news.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.global.security.JwtProvider;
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

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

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
    void 로그인하지_않으면_구독한_기사_목록은_401() throws Exception {
        mockMvc.perform(get("/api/news/subscriptions")).andExpect(status().isUnauthorized());
    }

    @Test
    void 로그인하면_구독한_기사_목록을_커서_응답으로_받는다() throws Exception {
        mockMvc.perform(get("/api/news/subscriptions")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtProvider.createAccessToken(MEMBER_ID, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.hasNext").isBoolean())
                .andExpect(jsonPath("$.nextCursor").hasJsonPath());
    }
}
