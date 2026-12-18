package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.collect.dto.ArticleContent;
import com.readme.domain.collect.entity.Article;
import com.readme.domain.collect.repository.ArticleRepository;
import com.readme.global.response.CursorResponse;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class ArticleLatestQueryTest {

    private static final Long SOURCE_ID = -11L;
    private static final Long OTHER_SOURCE_ID = -12L;
    private static final Long EMPTY_SOURCE_ID = -13L;
    private static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 12, 18, 10, 0);

    @Autowired
    private ArticleService articleService;

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void deleteData() {
        jdbcTemplate.update(
                "delete from article where source_id in (?, ?, ?)", SOURCE_ID, OTHER_SOURCE_ID, EMPTY_SOURCE_ID);
    }

    @Test
    void 첫_페이지는_발행_시각_최신순이고_시각이_같으면_id가_큰_글이_먼저다() {
        // given
        Long oldest = save(SOURCE_ID, "a", BASE_TIME);
        Long sameTimeSmallId = save(SOURCE_ID, "b", BASE_TIME.plusHours(1));
        Long newest = save(SOURCE_ID, "c", BASE_TIME.plusHours(2));
        Long sameTimeLargeId = save(SOURCE_ID, "d", BASE_TIME.plusHours(1));

        // when
        CursorResponse<ArticleContent> page = articleService.findLatestArticles(SOURCE_ID, null, null, 10);

        // then
        assertThat(page.items())
                .extracting(ArticleContent::id)
                .containsExactly(newest, sameTimeLargeId, sameTimeSmallId, oldest);
    }

    @Test
    void 글이_size보다_많으면_size개만_돌려주고_다음_커서를_준다() {
        // given
        save(SOURCE_ID, "a", BASE_TIME);
        Long second = save(SOURCE_ID, "b", BASE_TIME.plusHours(1));
        Long first = save(SOURCE_ID, "c", BASE_TIME.plusHours(2));

        // when
        CursorResponse<ArticleContent> page = articleService.findLatestArticles(SOURCE_ID, null, null, 2);

        // then
        assertThat(page.items()).extracting(ArticleContent::id).containsExactly(first, second);
        assertThat(page.hasNext()).isTrue();
        assertThat(page.nextCursor()).isNotBlank();
    }

    @Test
    void 글이_size와_같으면_마지막_페이지로_보고_다음_커서를_주지_않는다() {
        // given
        Long second = save(SOURCE_ID, "a", BASE_TIME);
        Long first = save(SOURCE_ID, "b", BASE_TIME.plusHours(1));

        // when
        CursorResponse<ArticleContent> page = articleService.findLatestArticles(SOURCE_ID, null, null, 2);

        // then
        assertThat(page.items()).extracting(ArticleContent::id).containsExactly(first, second);
        assertThat(page.hasNext()).isFalse();
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void 기준_시각보다_이른_글은_빠지고_기준_시각과_같은_글은_나온다() {
        // given
        save(SOURCE_ID, "a", BASE_TIME.minusSeconds(1));
        Long atBaseline = save(SOURCE_ID, "b", BASE_TIME);
        Long afterBaseline = save(SOURCE_ID, "c", BASE_TIME.plusHours(1));

        // when
        CursorResponse<ArticleContent> page = articleService.findLatestArticles(SOURCE_ID, BASE_TIME, null, 10);

        // then
        assertThat(page.items()).extracting(ArticleContent::id).containsExactly(afterBaseline, atBaseline);
    }

    @Test
    void 기준_시각이_null이면_오래된_글까지_모두_돌려준다() {
        // given
        Long veryOld = save(SOURCE_ID, "a", LocalDateTime.of(2000, 1, 1, 0, 0));
        Long recent = save(SOURCE_ID, "b", BASE_TIME);

        // when
        CursorResponse<ArticleContent> page = articleService.findLatestArticles(SOURCE_ID, null, null, 10);

        // then
        assertThat(page.items()).extracting(ArticleContent::id).containsExactly(recent, veryOld);
    }

    @Test
    void 다른_출처의_글은_더_최신이어도_나오지_않는다() {
        // given
        Long mine = save(SOURCE_ID, "a", BASE_TIME);
        save(OTHER_SOURCE_ID, "b", BASE_TIME.plusHours(1));

        // when
        CursorResponse<ArticleContent> page = articleService.findLatestArticles(SOURCE_ID, null, null, 10);

        // then
        assertThat(page.items()).extracting(ArticleContent::id).containsExactly(mine);
    }

    @Test
    void 글이_없는_출처이면_빈_목록과_마지막_페이지를_돌려준다() {
        // given
        save(OTHER_SOURCE_ID, "a", BASE_TIME);

        // when
        CursorResponse<ArticleContent> page = articleService.findLatestArticles(EMPTY_SOURCE_ID, null, null, 10);

        // then
        assertThat(page.items()).isEmpty();
        assertThat(page.hasNext()).isFalse();
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void 다음_커서로_이어_부르면_모든_글이_최신순으로_한_번씩_나온다() {
        // given
        Long first = save(SOURCE_ID, "a", BASE_TIME.plusHours(1));
        Long second = save(SOURCE_ID, "b", BASE_TIME.plusHours(2));
        Long third = save(SOURCE_ID, "c", BASE_TIME.plusHours(3));
        Long fourth = save(SOURCE_ID, "d", BASE_TIME.plusHours(4));
        Long fifth = save(SOURCE_ID, "e", BASE_TIME.plusHours(5));

        // when
        CursorResponse<ArticleContent> page1 = articleService.findLatestArticles(SOURCE_ID, null, null, 2);
        CursorResponse<ArticleContent> page2 =
                articleService.findLatestArticles(SOURCE_ID, null, page1.nextCursor(), 2);
        CursorResponse<ArticleContent> page3 =
                articleService.findLatestArticles(SOURCE_ID, null, page2.nextCursor(), 2);

        // then
        assertThat(page1.items()).extracting(ArticleContent::id).containsExactly(fifth, fourth);
        assertThat(page2.items()).extracting(ArticleContent::id).containsExactly(third, second);
        assertThat(page3.items()).extracting(ArticleContent::id).containsExactly(first);
        assertThat(page3.hasNext()).isFalse();
        assertThat(page3.nextCursor()).isNull();
    }

    @Test
    void 발행_시각이_같은_글이_페이지_경계에_걸려도_겹치거나_빠지지_않는다() {
        // given
        Long smallId = save(SOURCE_ID, "a", BASE_TIME);
        Long middleId = save(SOURCE_ID, "b", BASE_TIME);
        Long largeId = save(SOURCE_ID, "c", BASE_TIME);

        // when
        CursorResponse<ArticleContent> page1 = articleService.findLatestArticles(SOURCE_ID, null, null, 2);
        CursorResponse<ArticleContent> page2 =
                articleService.findLatestArticles(SOURCE_ID, null, page1.nextCursor(), 2);

        // then
        assertThat(page1.items()).extracting(ArticleContent::id).containsExactly(largeId, middleId);
        assertThat(page2.items()).extracting(ArticleContent::id).containsExactly(smallId);
        assertThat(page2.hasNext()).isFalse();
    }

    @Test
    void 다음_페이지에서도_기준_시각보다_이른_글은_빠진다() {
        // given
        save(SOURCE_ID, "a", BASE_TIME.minusHours(1));
        Long first = save(SOURCE_ID, "b", BASE_TIME.plusHours(1));
        Long second = save(SOURCE_ID, "c", BASE_TIME.plusHours(2));
        Long third = save(SOURCE_ID, "d", BASE_TIME.plusHours(3));

        // when
        CursorResponse<ArticleContent> page1 = articleService.findLatestArticles(SOURCE_ID, BASE_TIME, null, 2);
        CursorResponse<ArticleContent> page2 =
                articleService.findLatestArticles(SOURCE_ID, BASE_TIME, page1.nextCursor(), 2);

        // then
        assertThat(page1.items()).extracting(ArticleContent::id).containsExactly(third, second);
        assertThat(page2.items()).extracting(ArticleContent::id).containsExactly(first);
        assertThat(page2.hasNext()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void 커서가_빈_문자열이나_공백이면_첫_페이지를_돌려준다(String cursor) {
        // given
        Long older = save(SOURCE_ID, "a", BASE_TIME);
        Long newer = save(SOURCE_ID, "b", BASE_TIME.plusHours(1));

        // when
        CursorResponse<ArticleContent> page = articleService.findLatestArticles(SOURCE_ID, null, cursor, 10);

        // then
        assertThat(page.items()).extracting(ArticleContent::id).containsExactly(newer, older);
    }

    private Long save(Long sourceId, String guid, LocalDateTime publishedAt) {
        return articleRepository
                .save(new Article(sourceId, guid, "제목 " + guid, "요약", "https://example.com/" + guid, publishedAt))
                .getId();
    }
}
