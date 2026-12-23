package grep.teum.domain.techfeed.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.collect.dto.ArticleSaveRequest;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.collect.service.SourceService;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// 로컬 DB를 같이 쓰므로 실제 GeekNews 글을 지우고 시작한다. 테스트가 끝나면 되돌린다
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GeekNewsControllerTest {

    private static final String URL = "/api/public/tech-feeds/geeknews/articles";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ArticleService articleService;

    @Autowired
    private SourceService sourceService;

    @Test
    void 토큰_없이_목록을_볼_수_있다() throws Exception {
        Long sourceId = sourceService.findSourceIdByName("GeekNews").orElseThrow();
        articleService.deleteArticlesPublishedBefore(sourceId, LocalDateTime.of(9999, 1, 1, 0, 0));
        LocalDateTime publishedAt = LocalDateTime.now(ZoneId.of("Asia/Seoul"))
                .truncatedTo(ChronoUnit.SECONDS)
                .minusMinutes(1);
        String guid = UUID.randomUUID().toString();
        Long id = articleService.saveWithoutDuplicateCheck(new ArticleSaveRequest(
                sourceId, guid, "geeknews title", "요약", "https://news.hada.io/" + guid, publishedAt));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id))
                .andExpect(jsonPath("$.items[0].title").value("geeknews title"))
                .andExpect(jsonPath("$.items[0].content").value("요약"))
                .andExpect(jsonPath("$.items[0].source").value("GeekNews"))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 틀린_커서는_400이다() throws Exception {
        mockMvc.perform(get(URL).param("cursor", "!!!"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ARTICLE_INVALID_CURSOR_EXCEPTION"));
    }
}
