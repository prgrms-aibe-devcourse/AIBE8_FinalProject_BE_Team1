package com.readme.domain.blog.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readme.domain.collect.entity.Article;
import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.SourceDomain;
import com.readme.domain.collect.enums.SourceFormat;
import com.readme.domain.collect.repository.ArticleRepository;
import com.readme.domain.collect.repository.SourceRepository;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TechBlogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @ParameterizedTest
    @ValueSource(strings = {"없는 출처", "뉴스 출처", "꺼진 기술 블로그"})
    void 글을_보여_줄_기술_블로그가_아니면_404(String sourceCase) throws Exception {
        // given
        Long sourceId = switch (sourceCase) {
            case "없는 출처" -> Long.MAX_VALUE;
            case "뉴스 출처" -> saveSource(SourceDomain.NEWS, null).getId();
            default -> {
                Long id = saveSource(SourceDomain.TECH_BLOG, newSlug()).getId();
                jdbcTemplate.update("update source set enabled = false where id = ?", id);
                yield id;
            }
        };

        // when
        ResultActions result = getArticles(sourceId, null);

        // then
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TECH_BLOG_NOT_FOUND_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("기술 블로그를 찾을 수 없습니다."));
    }

    @Test
    void 커서를_해석할_수_없으면_400() throws Exception {
        // given
        Long sourceId = saveSource(SourceDomain.TECH_BLOG, newSlug()).getId();

        // when
        ResultActions result = getArticles(sourceId, "@@broken@@");

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ARTICLE_INVALID_CURSOR_EXCEPTION"));
    }

    @Test
    void 글의_요약은_content에_출처_이름은_source에_담아_준다() throws Exception {
        // given
        Source source = saveSource(SourceDomain.TECH_BLOG, newSlug());
        LocalDateTime publishedAt = LocalDateTime.of(2026, 12, 19, 10, 30);
        Article article = articleRepository.saveAndFlush(
                new Article(source.getId(), "guid-1", "글 제목", "글 요약", "https://blog.example.com/posts/1", publishedAt));

        // when
        ResultActions result = getArticles(source.getId(), null);

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(article.getId()))
                .andExpect(jsonPath("$.items[0].title").value("글 제목"))
                .andExpect(jsonPath("$.items[0].content").value("글 요약"))
                .andExpect(jsonPath("$.items[0].link").value("https://blog.example.com/posts/1"))
                .andExpect(jsonPath("$.items[0].source").value(source.getName()))
                .andExpect(jsonPath("$.items[0].date").value("2026-12-19T10:30:00"))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 회사_파일_목록은_켜진_기술_블로그만_id_순서로_주고_fileName에_slug를_담는다() throws Exception {
        // given
        Source disabledTechBlog = saveSource(SourceDomain.TECH_BLOG, newSlug());
        jdbcTemplate.update("update source set enabled = false where id = ?", disabledTechBlog.getId());
        Source news = saveSource(SourceDomain.NEWS, null);

        // when
        ResultActions result = mockMvc.perform(get("/api/public/tech-blogs"));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sourceId").isNumber())
                .andExpect(jsonPath("$[0].name").value("토스"))
                .andExpect(jsonPath("$[0].fileName").value("toss"))
                .andExpect(jsonPath("$[?(@.name == '%s')]", disabledTechBlog.getName())
                        .isEmpty())
                .andExpect(jsonPath("$[?(@.name == '%s')]", news.getName()).isEmpty());
    }

    private ResultActions getArticles(Long sourceId, String cursor) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/public/tech-blogs/{sourceId}/articles", sourceId);
        if (cursor != null) request.param("cursor", cursor);
        return mockMvc.perform(request);
    }

    private Source saveSource(SourceDomain domain, String slug) {
        String id = UUID.randomUUID().toString();
        return sourceRepository.saveAndFlush(new Source(
                "테스트 출처 " + id,
                slug,
                "https://blog.example.com/" + id + "/rss",
                SourceFormat.RSS_2_0,
                domain,
                "0 0 * * * *",
                null,
                null,
                Source.DEFAULT_SUMMARY_MAX_LENGTH));
    }

    private String newSlug() {
        return "test-" + UUID.randomUUID();
    }
}
