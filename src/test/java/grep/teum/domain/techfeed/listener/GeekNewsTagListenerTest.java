package grep.teum.domain.techfeed.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import grep.teum.domain.collect.dto.CollectCompletedEvent;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.keyword.service.KeywordService;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class GeekNewsTagListenerTest {

    private static final long MISSING_SOURCE_ID = 990_280_999L;
    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 22, 9, 0);
    private static final String KEYWORD_TITLE = "오픈AI, 새 모델 공개";
    private static final String NO_KEYWORD_TITLE = "오늘 전국 대체로 맑음";

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private KeywordService keywordService;

    private final List<Long> sourceIds = new ArrayList<>();
    private final List<Long> articleIds = new ArrayList<>();

    @AfterEach
    void deleteData() {
        for (Long articleId : articleIds) {
            jdbcTemplate.update("DELETE FROM geeknews_tag WHERE article_id = ?", articleId);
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
    void 테크_피드_출처의_새_글에_걸린_키워드마다_태그를_저장한다(CapturedOutput output) {
        long sourceId = insertSource(SourceDomain.TECH_FEED);
        long tagged = insertArticle(sourceId, KEYWORD_TITLE);
        Set<Long> expectedKeywordIds = keywordService.match(KEYWORD_TITLE, "요약").keywordIds();

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(tagged)));

        assertThat(expectedKeywordIds).isNotEmpty();
        assertThat(keywordIdsOf(tagged)).containsExactlyInAnyOrderElementsOf(expectedKeywordIds);
        assertThat(publishedAtsOf(tagged)).containsOnly(PUBLISHED_AT);
        assertThat(output).contains("GeekNews 태그 저장 sourceId=" + sourceId + " 글=1 태그=" + expectedKeywordIds.size());
    }

    @Test
    void 키워드가_걸리지_않은_글에는_태그를_저장하지_않는다() {
        long sourceId = insertSource(SourceDomain.TECH_FEED);
        long tagged = insertArticle(sourceId, KEYWORD_TITLE);
        long untagged = insertArticle(sourceId, NO_KEYWORD_TITLE);

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(tagged, untagged)));

        assertThat(keywordIdsOf(tagged)).isNotEmpty();
        assertThat(keywordIdsOf(untagged)).isEmpty();
    }

    @Test
    void 뉴스_출처의_이벤트는_무시한다() {
        long sourceId = insertSource(SourceDomain.NEWS);
        long articleId = insertArticle(sourceId, KEYWORD_TITLE);

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(articleId)));

        assertThat(keywordIdsOf(articleId)).isEmpty();
    }

    @Test
    void 새_글_목록이_비어_있으면_아무것도_하지_않는다(CapturedOutput output) {
        long sourceId = insertSource(SourceDomain.TECH_FEED);

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of()));

        assertThat(output).doesNotContain("GeekNews 태그 저장 sourceId=" + sourceId);
    }

    @Test
    void 출처_조회가_예외를_던져도_이벤트를_발행한_쪽으로_예외가_올라가지_않는다(CapturedOutput output) {
        long articleId = insertArticle(MISSING_SOURCE_ID, KEYWORD_TITLE);

        assertThatCode(() ->
                        eventPublisher.publishEvent(new CollectCompletedEvent(MISSING_SOURCE_ID, List.of(articleId))))
                .doesNotThrowAnyException();

        assertThat(keywordIdsOf(articleId)).isEmpty();
        assertThat(output).contains("GeekNews 태그 저장 중단 sourceId=" + MISSING_SOURCE_ID);
    }

    private long insertSource(SourceDomain domain) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO source (name, url, domain, format, collect_cron, enabled, created_at, updated_at)
                            VALUES (?, ?, ?, 'ATOM', '0 0 0 1 1 *', false, NOW(6), NOW(6))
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

    private long insertArticle(long sourceId, String title) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO article (source_id, guid, title, summary, link, published_at, created_at, updated_at)
                            VALUES (?, ?, ?, '요약', 'https://news.hada.io/topic?id=1', ?, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, sourceId);
                    statement.setString(2, UUID.randomUUID().toString());
                    statement.setString(3, title);
                    statement.setObject(4, PUBLISHED_AT);
                    return statement;
                },
                keyHolder);
        long articleId = keyHolder.getKey().longValue();
        articleIds.add(articleId);
        return articleId;
    }

    private List<Long> keywordIdsOf(long articleId) {
        return jdbcTemplate.queryForList(
                "SELECT keyword_id FROM geeknews_tag WHERE article_id = ?", Long.class, articleId);
    }

    private List<LocalDateTime> publishedAtsOf(long articleId) {
        return jdbcTemplate.queryForList(
                "SELECT published_at FROM geeknews_tag WHERE article_id = ?", LocalDateTime.class, articleId);
    }
}
