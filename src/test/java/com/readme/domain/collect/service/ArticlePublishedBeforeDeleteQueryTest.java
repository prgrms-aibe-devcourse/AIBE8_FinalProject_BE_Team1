package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.collect.entity.Article;
import com.readme.domain.collect.repository.ArticleRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class ArticlePublishedBeforeDeleteQueryTest {

    private static final Long SOURCE_ID = -21L;
    private static final Long OTHER_SOURCE_ID = -22L;
    private static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 12, 12, 10, 0);

    @Autowired
    private ArticleService articleService;

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void deleteData() {
        jdbcTemplate.update("delete from article where source_id in (?, ?)", SOURCE_ID, OTHER_SOURCE_ID);
    }

    @Test
    void 기준_시각보다_먼저_발행된_그_출처의_글만_지우고_지운_수를_돌려준다() {
        // given
        save(SOURCE_ID, "old-1", BASE_TIME.minusDays(1));
        save(SOURCE_ID, "old-2", BASE_TIME.minusSeconds(1));
        Long sameTime = save(SOURCE_ID, "same", BASE_TIME);
        Long newer = save(SOURCE_ID, "new", BASE_TIME.plusSeconds(1));
        Long otherSource = save(OTHER_SOURCE_ID, "other-old", BASE_TIME.minusDays(1));

        // when
        int deleted = articleService.deleteArticlesPublishedBefore(SOURCE_ID, BASE_TIME);

        // then
        assertThat(deleted).isEqualTo(2);
        assertThat(remainingIds()).containsExactlyInAnyOrder(sameTime, newer, otherSource);
    }

    private List<Long> remainingIds() {
        return jdbcTemplate.queryForList(
                "select id from article where source_id in (?, ?)", Long.class, SOURCE_ID, OTHER_SOURCE_ID);
    }

    private Long save(Long sourceId, String guid, LocalDateTime publishedAt) {
        return articleRepository
                .save(new Article(sourceId, guid, "제목 " + guid, "요약", "https://example.com/" + guid, publishedAt))
                .getId();
    }
}
