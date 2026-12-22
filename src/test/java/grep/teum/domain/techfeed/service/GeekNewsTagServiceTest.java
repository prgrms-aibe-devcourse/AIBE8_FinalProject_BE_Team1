package grep.teum.domain.techfeed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.service.ArticleService;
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
class GeekNewsTagServiceTest {

    private static final LocalDateTime CUTOFF = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime BEFORE_CUTOFF = CUTOFF.minusHours(1);
    private static final long KEYWORD_ID = 990_280L;

    @Autowired
    private GeekNewsTagService geekNewsTagService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private ArticleService articleService;

    private final List<Long> sourceIds = new ArrayList<>();
    private final List<Long> articleIds = new ArrayList<>();

    @AfterEach
    void deleteData() {
        for (Long articleId : articleIds) {
            jdbcTemplate.update("DELETE FROM geeknews_tag WHERE article_id = ?", articleId);
            jdbcTemplate.update("DELETE FROM article WHERE id = ?", articleId);
        }
        for (Long sourceId : sourceIds) {
            jdbcTemplate.update("DELETE FROM source WHERE id = ?", sourceId);
        }
    }

    @Test
    void cutoff보다_먼저_발행된_GeekNews_글은_태그와_글이_모두_지워진다() {
        long old = insertTaggedArticle(insertSource(SourceDomain.TECH_FEED), BEFORE_CUTOFF);

        geekNewsTagService.deletePublishedBefore(CUTOFF);

        assertThat(rowCounts(old)).containsExactly(0, 0);
    }

    @Test
    void cutoff와_같거나_뒤에_발행된_글은_태그와_글이_남는다() {
        long source = insertSource(SourceDomain.TECH_FEED);
        long atCutoff = insertTaggedArticle(source, CUTOFF);
        long afterCutoff = insertTaggedArticle(source, CUTOFF.plusMinutes(1));

        geekNewsTagService.deletePublishedBefore(CUTOFF);

        assertThat(rowCounts(atCutoff)).containsExactly(1, 1);
        assertThat(rowCounts(afterCutoff)).containsExactly(1, 1);
    }

    @Test
    void 태그가_없는_GeekNews_글도_cutoff_전이면_지워진다() {
        long untagged = insertArticle(insertSource(SourceDomain.TECH_FEED), BEFORE_CUTOFF);

        int deleted = geekNewsTagService.deletePublishedBefore(CUTOFF);

        assertThat(rowCounts(untagged)).containsExactly(0, 0);
        assertThat(deleted).isGreaterThanOrEqualTo(1);
    }

    @Test
    void 뉴스와_기술_블로그_출처의_오래된_글은_남는다() {
        long news = insertArticle(insertSource(SourceDomain.NEWS), BEFORE_CUTOFF);
        long techBlog = insertArticle(insertSource(SourceDomain.TECH_BLOG), BEFORE_CUTOFF);

        geekNewsTagService.deletePublishedBefore(CUTOFF);

        assertThat(rowCounts(news)).containsExactly(0, 1);
        assertThat(rowCounts(techBlog)).containsExactly(0, 1);
    }

    @Test
    void 글을_지우다_실패하면_먼저_지운_태그도_롤백된다() {
        long old = insertTaggedArticle(insertSource(SourceDomain.TECH_FEED), BEFORE_CUTOFF);
        doThrow(new IllegalStateException("글 삭제 실패")).when(articleService).deleteArticlesPublishedBefore(any(), any());

        assertThatThrownBy(() -> geekNewsTagService.deletePublishedBefore(CUTOFF))
                .isInstanceOf(IllegalStateException.class);

        assertThat(rowCounts(old)).containsExactly(1, 1);
    }

    private long insertTaggedArticle(long sourceId, LocalDateTime publishedAt) {
        long articleId = insertArticle(sourceId, publishedAt);
        jdbcTemplate.update(
                "INSERT INTO geeknews_tag (article_id, keyword_id, published_at, created_at, updated_at)"
                        + " VALUES (?, ?, ?, NOW(6), NOW(6))",
                articleId,
                KEYWORD_ID,
                publishedAt);
        return articleId;
    }

    private long insertArticle(long sourceId, LocalDateTime publishedAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO article (source_id, guid, title, summary, link, published_at, created_at, updated_at)
                            VALUES (?, ?, '제목', '요약', 'https://news.hada.io/topic?id=1', ?, NOW(6), NOW(6))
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
                            VALUES (?, ?, ?, 'ATOM', '0 0 0 1 1 *', true, NOW(6), NOW(6))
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
        Integer tags = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM geeknews_tag WHERE article_id = ?", Integer.class, articleId);
        Integer articles =
                jdbcTemplate.queryForObject("SELECT COUNT(*) FROM article WHERE id = ?", Integer.class, articleId);
        return List.of(tags, articles);
    }
}
