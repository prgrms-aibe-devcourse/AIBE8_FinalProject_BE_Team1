package grep.teum.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
class NewsCleanupServiceTest {

    private static final LocalDateTime CUTOFF = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime BEFORE_CUTOFF = CUTOFF.minusHours(1);
    private static final long KEYWORD_ID = 990_262L;

    @Autowired
    private NewsCleanupService newsCleanupService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private ArticleService articleService;

    private final List<Long> sourceIds = new ArrayList<>();
    private final List<Long> articleIds = new ArrayList<>();

    @AfterEach
    void deleteData() {
        for (Long articleId : articleIds) {
            jdbcTemplate.update("DELETE FROM news_tag WHERE article_id = ?", articleId);
            jdbcTemplate.update("DELETE FROM article_category WHERE article_id = ?", articleId);
            jdbcTemplate.update("DELETE FROM news_article WHERE article_id = ?", articleId);
            jdbcTemplate.update("DELETE FROM article WHERE id = ?", articleId);
        }
        for (Long sourceId : sourceIds) {
            jdbcTemplate.update("DELETE FROM source WHERE id = ?", sourceId);
        }
    }

    @Test
    void cutoff보다_먼저_발행된_뉴스_기사는_태그_카테고리_뉴스_정보_글이_모두_지워진다() {
        long newsSource = insertSource(SourceDomain.NEWS);
        long old = insertNews(newsSource, BEFORE_CUTOFF);

        newsCleanupService.deletePublishedBefore(CUTOFF);

        assertThat(rowCounts(old)).containsExactly(0, 0, 0, 0);
    }

    @Test
    void 키워드가_안_걸려_뉴스_정보가_없는_글도_cutoff_전이면_지워진다() {
        long newsSource = insertSource(SourceDomain.NEWS);
        long untagged = insertArticle(newsSource, BEFORE_CUTOFF);

        newsCleanupService.deletePublishedBefore(CUTOFF);

        assertThat(articleExists(untagged)).isFalse();
    }

    @Test
    void cutoff와_같거나_뒤에_발행된_기사는_네_테이블_모두_남는다() {
        long newsSource = insertSource(SourceDomain.NEWS);
        long atCutoff = insertNews(newsSource, CUTOFF);
        long afterCutoff = insertNews(newsSource, CUTOFF.plusMinutes(1));

        newsCleanupService.deletePublishedBefore(CUTOFF);

        assertThat(rowCounts(atCutoff)).containsExactly(1, 1, 1, 1);
        assertThat(rowCounts(afterCutoff)).containsExactly(1, 1, 1, 1);
    }

    @Test
    void 기술_블로그와_테크_피드_출처의_오래된_글은_남는다() {
        long techBlog = insertArticle(insertSource(SourceDomain.TECH_BLOG), BEFORE_CUTOFF);
        long techFeed = insertArticle(insertSource(SourceDomain.TECH_FEED), BEFORE_CUTOFF);

        newsCleanupService.deletePublishedBefore(CUTOFF);

        assertThat(articleExists(techBlog)).isTrue();
        assertThat(articleExists(techFeed)).isTrue();
    }

    @Test
    void 뉴스_출처마다_지운_글_수를_더해_돌려준다() {
        long firstSource = insertSource(SourceDomain.NEWS);
        long secondSource = insertSource(SourceDomain.NEWS);
        insertNews(firstSource, BEFORE_CUTOFF);
        insertArticle(firstSource, BEFORE_CUTOFF);
        insertNews(secondSource, BEFORE_CUTOFF);
        insertNews(secondSource, CUTOFF);
        insertArticle(insertSource(SourceDomain.TECH_BLOG), BEFORE_CUTOFF);

        int deleted = newsCleanupService.deletePublishedBefore(CUTOFF);

        assertThat(deleted).isEqualTo(3);
    }

    @Test
    void 글을_지우다_실패하면_먼저_지운_태그_카테고리_뉴스_정보도_롤백된다() {
        long newsSource = insertSource(SourceDomain.NEWS);
        long old = insertNews(newsSource, BEFORE_CUTOFF);
        doThrow(new IllegalStateException("글 삭제 실패")).when(articleService).deleteArticlesPublishedBefore(any(), any());

        assertThatThrownBy(() -> newsCleanupService.deletePublishedBefore(CUTOFF))
                .isInstanceOf(IllegalStateException.class);

        assertThat(rowCounts(old)).containsExactly(1, 1, 1, 1);
    }

    private long insertNews(long sourceId, LocalDateTime publishedAt) {
        long articleId = insertArticle(sourceId, publishedAt);
        jdbcTemplate.update("""
                INSERT INTO news_article
                    (article_id, publisher_name, publisher_domain, block, is_representative, published_at,
                     created_at, updated_at)
                VALUES (?, '테스트 언론사', 'example.com', ?, true, ?, NOW(6), NOW(6))
                """, articleId, Block.NEWS.name(), publishedAt);
        jdbcTemplate.update(
                "INSERT INTO article_category (article_id, category, created_at, updated_at)"
                        + " VALUES (?, ?, NOW(6), NOW(6))",
                articleId,
                Category.AI.name());
        jdbcTemplate.update(
                "INSERT INTO news_tag (article_id, keyword_id, created_at, updated_at) VALUES (?, ?, NOW(6), NOW(6))",
                articleId,
                KEYWORD_ID);
        return articleId;
    }

    private long insertArticle(long sourceId, LocalDateTime publishedAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO article (source_id, guid, title, summary, link, published_at, created_at, updated_at)
                            VALUES (?, ?, '제목', '요약', 'https://example.com', ?, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, sourceId);
                    statement.setString(2, UUID.randomUUID().toString());
                    statement.setObject(3, publishedAt);
                    return statement;
                },
                keyHolder);
        long articleId = keyHolder.getKey().longValue();
        articleIds.add(articleId);
        return articleId;
    }

    private long insertSource(SourceDomain domain) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO source (name, url, domain, format, collect_cron, enabled, created_at, updated_at)
                            VALUES (?, ?, ?, 'RSS_2_0', '0 0 0 1 1 *', true, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    String unique = UUID.randomUUID().toString();
                    statement.setString(1, "테스트 출처 " + unique);
                    statement.setString(2, "https://example.com/feed/" + unique);
                    statement.setString(3, domain.name());
                    return statement;
                },
                keyHolder);
        long sourceId = keyHolder.getKey().longValue();
        sourceIds.add(sourceId);
        return sourceId;
    }

    private List<Integer> rowCounts(long articleId) {
        return List.of(
                count("news_tag", articleId),
                count("article_category", articleId),
                count("news_article", articleId),
                articleExists(articleId) ? 1 : 0);
    }

    private int count(String table, long articleId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE article_id = ?", Integer.class, articleId);
    }

    private boolean articleExists(long articleId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM article WHERE id = ?", Integer.class, articleId) > 0;
    }
}
