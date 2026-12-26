package grep.teum.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.news.dto.newsdata.NewsDataArticle;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.repository.NewsArticleRepository;
import grep.teum.domain.news.repository.NewsEventRepository;
import grep.teum.domain.news.service.NewsArticleService;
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
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
class NewsDataArticleSaverTest {

    private static final LocalDateTime SEOUL_PUBLISHED_AT = LocalDateTime.of(2026, 12, 9, 9, 0);

    @Autowired
    private NewsDataArticleSaver articleSaver;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private NewsArticleService newsArticleService;

    @MockitoSpyBean
    private NewsArticleRepository newsArticleRepository;

    @MockitoSpyBean
    private NewsEventRepository newsEventRepository;

    private final List<Long> sourceIds = new ArrayList<>();

    @AfterEach
    void deleteData() {
        for (Long sourceId : sourceIds) {
            List<Long> eventIds = jdbcTemplate.queryForList(
                    "SELECT event_id FROM news_article WHERE event_id IS NOT NULL"
                            + " AND article_id IN (SELECT id FROM article WHERE source_id = ?)",
                    Long.class,
                    sourceId);
            for (String table : List.of("news_tag", "article_category", "news_article")) {
                jdbcTemplate.update(
                        "DELETE FROM " + table + " WHERE article_id IN (SELECT id FROM article WHERE source_id = ?)",
                        sourceId);
            }
            eventIds.forEach(eventId -> jdbcTemplate.update("DELETE FROM news_event WHERE id = ?", eventId));
            jdbcTemplate.update("DELETE FROM article WHERE source_id = ?", sourceId);
            jdbcTemplate.update("DELETE FROM source WHERE id = ?", sourceId);
        }
    }

    @Test
    void 새_기사면_article과_뉴스_블록_news_article이_함께_저장되고_true다() {
        long sourceId = insertSource();
        NewsDataArticle article = article();

        boolean saved = articleSaver.save(sourceId, article, Category.AI);

        Long articleId = articleIdOf(sourceId, article.id());
        assertThat(saved).isTrue();
        assertThat(articleId).isNotNull();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT published_at FROM article WHERE id = ?", LocalDateTime.class, articleId))
                .isEqualTo(SEOUL_PUBLISHED_AT);
        assertThat(jdbcTemplate.queryForMap(
                        "SELECT block, publisher_name, publisher_domain FROM news_article WHERE article_id = ?",
                        articleId))
                .containsEntry("block", "NEWS")
                .containsEntry("publisher_name", "Reuters")
                .containsEntry("publisher_domain", "reuters.com");
        assertThat(categoriesOf(sourceId)).containsExactly("AI");
    }

    @Test
    void 같은_guid가_이미_있으면_아무것도_더_저장하지_않고_false다() {
        long sourceId = insertSource();
        NewsDataArticle article = article();
        articleSaver.save(sourceId, article, Category.AI);

        boolean saved = articleSaver.save(sourceId, article, Category.AI);

        assertThat(saved).isFalse();
        assertThat(articleCountOf(sourceId)).isEqualTo(1);
        assertThat(newsArticleCountOf(sourceId)).isEqualTo(1);
        verify(newsArticleService, times(1)).createNewsDataArticle(any(), any());
    }

    @Test
    void 이미_저장된_기사가_다른_카테고리_검색에서_나오면_그_카테고리만_더하고_false다() {
        long sourceId = insertSource();
        NewsDataArticle article = article();
        articleSaver.save(sourceId, article, Category.AI);
        long tagsBefore = tagCountOf(sourceId);
        long eventsBefore = eventCount();

        boolean saved = articleSaver.save(sourceId, article, Category.DEV);

        assertThat(saved).isFalse();
        assertThat(articleCountOf(sourceId)).isEqualTo(1);
        assertThat(newsArticleCountOf(sourceId)).isEqualTo(1);
        assertThat(categoriesOf(sourceId)).containsExactlyInAnyOrder("AI", "DEV");
        assertThat(tagCountOf(sourceId)).isEqualTo(tagsBefore);
        assertThat(eventCount()).isEqualTo(eventsBefore);
        verify(newsArticleService, times(1)).createNewsDataArticle(any(), any());
    }

    @Test
    void 이미_저장된_기사가_같은_카테고리_검색에서_다시_나오면_카테고리가_늘지_않는다() {
        long sourceId = insertSource();
        NewsDataArticle article = article();
        articleSaver.save(sourceId, article, Category.DEV);

        boolean saved = articleSaver.save(sourceId, article, Category.DEV);

        assertThat(saved).isFalse();
        assertThat(categoriesOf(sourceId)).containsExactlyInAnyOrder("AI", "DEV");
    }

    @Test
    void 뉴스_기사_등록이_실패하면_article도_롤백되어_남지_않는다() {
        long sourceId = insertSource();
        IllegalStateException failure = new IllegalStateException("등록 실패");
        doThrow(failure).when(newsArticleService).createNewsDataArticle(any(), any());

        assertThatThrownBy(() -> articleSaver.save(sourceId, article(), Category.AI))
                .isSameAs(failure);

        assertThat(articleCountOf(sourceId)).isZero();
        assertThat(newsArticleCountOf(sourceId)).isZero();
    }

    @Test
    void 사건을_만든_뒤_뉴스_기사_저장이_실패하면_사건도_롤백되어_남지_않는다() {
        long sourceId = insertSource();
        long eventsBefore = eventCount();
        IllegalStateException failure = new IllegalStateException("저장 실패");
        doThrow(failure).when(newsArticleRepository).save(any());

        assertThatThrownBy(() -> articleSaver.save(sourceId, article("트랜잭션 롤백검증 사건묶기"), Category.AI))
                .isInstanceOf(InvalidDataAccessApiUsageException.class)
                .cause()
                .isSameAs(failure);

        verify(newsEventRepository).save(any());
        assertThat(eventCount()).isEqualTo(eventsBefore);
        assertThat(articleCountOf(sourceId)).isZero();
        assertThat(newsArticleCountOf(sourceId)).isZero();
    }

    private List<String> categoriesOf(long sourceId) {
        return jdbcTemplate.queryForList(
                "SELECT category FROM article_category WHERE article_id IN (SELECT id FROM article WHERE source_id = ?)",
                String.class,
                sourceId);
    }

    private long tagCountOf(long sourceId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM news_tag WHERE article_id IN (SELECT id FROM article WHERE source_id = ?)",
                Long.class,
                sourceId);
    }

    private long eventCount() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM news_event", Long.class);
    }

    private NewsDataArticle article() {
        return article("오픈AI, 새 모델 공개");
    }

    private NewsDataArticle article(String title) {
        return new NewsDataArticle(
                "nd-" + UUID.randomUUID(),
                title,
                "https://www.reuters.com/world/" + UUID.randomUUID(),
                "요약",
                "2026-12-09T00:00:00Z",
                "korean",
                List.of("technology"),
                false,
                new NewsDataArticle.Source("Reuters", "https://www.reuters.com"));
    }

    private long insertSource() {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO source (name, url, domain, format, collect_cron, enabled, created_at, updated_at)
                            VALUES ('테스트 출처', ?, ?, 'RSS_2_0', '0 0 0 * * *', false, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setString(1, "https://example.com/feed/" + UUID.randomUUID());
                    statement.setString(2, SourceDomain.NEWS.name());
                    return statement;
                },
                keyHolder);
        long sourceId = keyHolder.getKey().longValue();
        sourceIds.add(sourceId);
        return sourceId;
    }

    private Long articleIdOf(long sourceId, String guid) {
        return jdbcTemplate
                .queryForList("SELECT id FROM article WHERE source_id = ? AND guid = ?", Long.class, sourceId, guid)
                .stream()
                .findFirst()
                .orElse(null);
    }

    private long articleCountOf(long sourceId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM article WHERE source_id = ?", Long.class, sourceId);
    }

    private long newsArticleCountOf(long sourceId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM news_article WHERE article_id IN (SELECT id FROM article WHERE source_id = ?)",
                Long.class,
                sourceId);
    }
}
