package grep.teum.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.service.event.TitleNounExtractor;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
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
    private static final LocalDateTime AFTER_CUTOFF = CUTOFF.plusMinutes(1);
    private static final String SADD_LONG = "'사드기밀 유출' 정의용-정경두 1심 선고유예…서주석 집행유예 2년";
    private static final String SADD_SHORT = "사드기밀 유출 정의용 정경두 1심 선고유예";

    @Autowired
    private NewsCleanupService newsCleanupService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TitleNounExtractor titleNounExtractor;

    @MockitoSpyBean
    private ArticleService articleService;

    private final List<Long> sourceIds = new ArrayList<>();
    private final List<Long> articleIds = new ArrayList<>();
    private final List<Long> eventIds = new ArrayList<>();

    @AfterEach
    void deleteData() {
        for (Long articleId : articleIds) {
            jdbcTemplate.update("DELETE FROM news_tag WHERE article_id = ?", articleId);
            jdbcTemplate.update("DELETE FROM article_category WHERE article_id = ?", articleId);
            jdbcTemplate.update("DELETE FROM news_article WHERE article_id = ?", articleId);
            jdbcTemplate.update("DELETE FROM article WHERE id = ?", articleId);
        }
        for (Long eventId : eventIds) {
            jdbcTemplate.update("DELETE FROM news_event WHERE id = ?", eventId);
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

    @Test
    void 대표가_지워진_사건은_남은_기사_중_등급이_높은_기사가_대표가_되고_대표_명사가_그_기사_명사로_바뀐다() {
        long newsSource = insertSource(SourceDomain.NEWS);
        long event = insertEvent("옛 대표 명사");
        long oldRepresentative =
                insertEventNews(newsSource, event, "it.chosun.com", SADD_LONG, "요약", true, BEFORE_CUTOFF);
        long ungraded = insertEventNews(newsSource, event, "reuters.com", SADD_LONG, "요약", false, AFTER_CUTOFF);
        long grade2 = insertEventNews(newsSource, event, "news1.kr", SADD_SHORT, "", false, AFTER_CUTOFF);

        newsCleanupService.deletePublishedBefore(CUTOFF);

        assertThat(articleExists(oldRepresentative)).isFalse();
        assertThat(representativeIds(event)).containsExactly(grade2);
        assertThat(isRepresentative(ungraded)).isFalse();
        assertThat(repNouns(event)).isEqualTo(String.join(" ", new TreeSet<>(titleNounExtractor.extract(SADD_SHORT))));
    }

    @Test
    void 대표가_남아_있는_사건은_다시_고르지_않아_대표가_하나이고_대표_명사가_그대로다() {
        long newsSource = insertSource(SourceDomain.NEWS);
        long event = insertEvent("남은 대표 명사");
        long representative = insertEventNews(newsSource, event, "reuters.com", SADD_LONG, "", true, AFTER_CUTOFF);
        insertEventNews(newsSource, event, "it.chosun.com", SADD_SHORT, "요약", false, AFTER_CUTOFF);
        insertEventNews(newsSource, event, "it.chosun.com", SADD_SHORT, "요약", false, BEFORE_CUTOFF);

        newsCleanupService.deletePublishedBefore(CUTOFF);

        assertThat(representativeIds(event)).containsExactly(representative);
        assertThat(repNouns(event)).isEqualTo("남은 대표 명사");
    }

    @Test
    void 기사가_모두_지워진_사건은_삭제되고_기사가_남은_사건은_남는다() {
        long newsSource = insertSource(SourceDomain.NEWS);
        long emptied = insertEvent("지워질 사건");
        insertEventNews(newsSource, emptied, "reuters.com", SADD_LONG, "요약", true, BEFORE_CUTOFF);
        insertEventNews(newsSource, emptied, "reuters.com", SADD_SHORT, "요약", false, BEFORE_CUTOFF);
        long kept = insertEvent("남을 사건");
        insertEventNews(newsSource, kept, "reuters.com", SADD_LONG, "요약", true, AFTER_CUTOFF);

        newsCleanupService.deletePublishedBefore(CUTOFF);

        assertThat(eventExists(emptied)).isFalse();
        assertThat(eventExists(kept)).isTrue();
    }

    private long insertEvent(String repNouns) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO news_event (block, rep_nouns, created_at, updated_at)
                            VALUES ('NEWS', ?, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setString(1, repNouns);
                    return statement;
                },
                keyHolder);
        long eventId = keyHolder.getKey().longValue();
        eventIds.add(eventId);
        return eventId;
    }

    private long insertEventNews(
            long sourceId,
            long eventId,
            String publisherDomain,
            String title,
            String summary,
            boolean representative,
            LocalDateTime publishedAt) {
        long articleId = insertArticle(sourceId, title, summary, publishedAt);
        jdbcTemplate.update("""
                INSERT INTO news_article
                    (article_id, event_id, publisher_name, publisher_domain, block, is_representative, published_at,
                     created_at, updated_at)
                VALUES (?, ?, '테스트 언론사', ?, ?, ?, ?, NOW(6), NOW(6))
                """, articleId, eventId, publisherDomain, Block.NEWS.name(), representative, publishedAt);
        return articleId;
    }

    private List<Long> representativeIds(long eventId) {
        return jdbcTemplate.queryForList(
                "SELECT article_id FROM news_article WHERE event_id = ? AND is_representative = true",
                Long.class,
                eventId);
    }

    private boolean isRepresentative(long articleId) {
        return jdbcTemplate.queryForObject(
                "SELECT is_representative FROM news_article WHERE article_id = ?", Boolean.class, articleId);
    }

    private String repNouns(long eventId) {
        return jdbcTemplate.queryForObject("SELECT rep_nouns FROM news_event WHERE id = ?", String.class, eventId);
    }

    private boolean eventExists(long eventId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM news_event WHERE id = ?", Integer.class, eventId) > 0;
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
        return insertArticle(sourceId, "제목", "요약", publishedAt);
    }

    private long insertArticle(long sourceId, String title, String summary, LocalDateTime publishedAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO article (source_id, guid, title, summary, link, published_at, created_at, updated_at)
                            VALUES (?, ?, ?, ?, 'https://example.com', ?, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, sourceId);
                    statement.setString(2, UUID.randomUUID().toString());
                    statement.setString(3, title);
                    statement.setString(4, summary);
                    statement.setObject(5, publishedAt);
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
