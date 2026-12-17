package com.readme.domain.news.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.readme.domain.collect.dto.CollectCompletedEvent;
import com.readme.domain.collect.enums.SourceDomain;
import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.service.NewsArticleService;
import com.readme.domain.news.service.NewsListService;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class RssNewsListenerTest {

    private static final long MISSING_SOURCE_ID = 990_129_999L;
    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 16, 9, 0);
    private static final String ETODAY_TITLE = "오픈AI, 새 모델 공개";
    private static final String TECHCRUNCH_TITLE = "Apple said it will ship a new laptop";
    private static final String NO_KEYWORD_TITLE = "오늘 전국 대체로 맑음";

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private NewsListService newsListService;

    @MockitoSpyBean
    private NewsArticleService newsArticleService;

    private final List<Long> sourceIds = new ArrayList<>();
    private final List<Long> articleIds = new ArrayList<>();

    @BeforeEach
    void deleteListCache() {
        redisTemplate.delete(redisTemplate.keys("news:list:*"));
    }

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
    void 이벤트를_발행하면_리스너가_새_글을_뉴스_기사와_카테고리와_태그로_저장한다(CapturedOutput output) {
        long sourceId = insertSource(SourceDomain.NEWS);
        long etoday = insertArticle(sourceId, ETODAY_TITLE, "https://www.etoday.co.kr/news/1");
        long techCrunch = insertArticle(sourceId, TECHCRUNCH_TITLE, "https://techcrunch.com/2026/12/16/laptop/");

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(etoday, techCrunch)));

        assertThat(publisherOf(etoday)).isEqualTo("이투데이");
        assertThat(publisherOf(techCrunch)).isEqualTo("TechCrunch");
        assertThat(categoriesOf(etoday)).containsExactly(Category.AI.name());
        assertThat(categoriesOf(techCrunch)).containsExactly(Category.ETC.name());
        assertThat(tagCountOf(etoday)).isEqualTo(2);
        assertThat(output).contains("RSS 뉴스 등록 sourceId=" + sourceId + " 저장=2 건너뜀=0 제외=0 언론사없음=0 실패=0");
    }

    @Test
    void 새_글_목록이_비어_있으면_아무것도_저장하지_않는다(CapturedOutput output) {
        long sourceId = insertSource(SourceDomain.NEWS);

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of()));

        verify(newsArticleService, never()).createNewsArticle(any(), any());
        assertThat(output).doesNotContain("RSS 뉴스 등록 sourceId=" + sourceId);
    }

    @Test
    void 뉴스가_아닌_출처의_이벤트는_무시한다() {
        long sourceId = insertSource(SourceDomain.TECH_BLOG);
        long articleId = insertArticle(sourceId, ETODAY_TITLE, "https://www.etoday.co.kr/news/1");

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(articleId)));

        verify(newsArticleService, never()).createNewsArticle(any(), any());
        assertThat(publisherOf(articleId)).isNull();
    }

    @Test
    void 언론사를_찾지_못한_링크는_건너뛰고_나머지는_등록한다(CapturedOutput output) {
        long sourceId = insertSource(SourceDomain.NEWS);
        long unknown = insertArticle(sourceId, ETODAY_TITLE, "https://fakeetoday.co.kr/news/1");
        long etoday = insertArticle(sourceId, ETODAY_TITLE, "https://www.etoday.co.kr/news/2");

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(unknown, etoday)));

        assertThat(publisherOf(unknown)).isNull();
        assertThat(publisherOf(etoday)).isEqualTo("이투데이");
        assertThat(output).contains("언론사를 찾지 못해 건너뜀 articleId=" + unknown);
        assertThat(output).contains("RSS 뉴스 등록 sourceId=" + sourceId + " 저장=1 건너뜀=0 제외=0 언론사없음=1 실패=0");
    }

    @Test
    void 글_하나의_등록이_실패해도_나머지_글은_등록된다(CapturedOutput output) {
        long sourceId = insertSource(SourceDomain.NEWS);
        long first = insertArticle(sourceId, ETODAY_TITLE, "https://www.etoday.co.kr/news/1");
        long failing = insertArticle(sourceId, ETODAY_TITLE, "https://www.etoday.co.kr/news/2");
        long last = insertArticle(sourceId, TECHCRUNCH_TITLE, "https://techcrunch.com/2026/12/16/laptop/");
        doThrow(new IllegalStateException("등록 실패"))
                .when(newsArticleService)
                .createNewsArticle(any(), argThat(item -> item.articleId().equals(failing)));

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(first, failing, last)));

        assertThat(publisherOf(first)).isEqualTo("이투데이");
        assertThat(publisherOf(failing)).isNull();
        assertThat(publisherOf(last)).isEqualTo("TechCrunch");
        assertThat(output).contains("뉴스 기사 등록 실패 articleId=" + failing);
        assertThat(output).contains("RSS 뉴스 등록 sourceId=" + sourceId + " 저장=2 건너뜀=0 제외=0 언론사없음=0 실패=1");
    }

    @Test
    void 출처_조회가_예외를_던져도_이벤트를_발행한_쪽으로_예외가_올라가지_않는다(CapturedOutput output) {
        long articleId = insertArticle(MISSING_SOURCE_ID, ETODAY_TITLE, "https://www.etoday.co.kr/news/1");

        assertThatCode(() ->
                        eventPublisher.publishEvent(new CollectCompletedEvent(MISSING_SOURCE_ID, List.of(articleId))))
                .doesNotThrowAnyException();

        assertThat(publisherOf(articleId)).isNull();
        assertThat(output).contains("RSS 뉴스 등록 중단 sourceId=" + MISSING_SOURCE_ID);
    }

    @Test
    void 새_기사가_저장되면_실시간_목록_캐시_6개만_지우고_뉴스_블록_캐시는_남긴다() {
        long sourceId = insertSource(SourceDomain.NEWS);
        long etoday = insertArticle(sourceId, ETODAY_TITLE, "https://www.etoday.co.kr/news/1");
        fillListCache();

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(etoday)));

        assertThat(redisTemplate.keys("news:list:*")).containsExactlyInAnyOrderElementsOf(listKeys(Block.NEWS));
    }

    @Test
    void 이미_등록된_기사만_오면_캐시를_지우지_않는다(CapturedOutput output) {
        long sourceId = insertSource(SourceDomain.NEWS);
        long etoday = insertArticle(sourceId, ETODAY_TITLE, "https://www.etoday.co.kr/news/1");
        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(etoday)));
        fillListCache();

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(etoday)));

        assertThat(output).contains("RSS 뉴스 등록 sourceId=" + sourceId + " 저장=0 건너뜀=1 제외=0 언론사없음=0 실패=0");
        assertThat(redisTemplate.keys("news:list:*")).containsExactlyInAnyOrderElementsOf(allListKeys());
    }

    @Test
    void 키워드가_걸리지_않아_제외된_기사만_오면_캐시를_지우지_않는다(CapturedOutput output) {
        long sourceId = insertSource(SourceDomain.NEWS);
        long excluded = insertArticle(sourceId, NO_KEYWORD_TITLE, "https://www.etoday.co.kr/news/1");
        fillListCache();

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(excluded)));

        assertThat(output).contains("RSS 뉴스 등록 sourceId=" + sourceId + " 저장=0 건너뜀=0 제외=1 언론사없음=0 실패=0");
        assertThat(redisTemplate.keys("news:list:*")).containsExactlyInAnyOrderElementsOf(allListKeys());
    }

    @Test
    void 뉴스가_아닌_출처의_이벤트는_캐시를_지우지_않는다() {
        long sourceId = insertSource(SourceDomain.TECH_BLOG);
        long articleId = insertArticle(sourceId, ETODAY_TITLE, "https://www.etoday.co.kr/news/1");
        fillListCache();

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(articleId)));

        assertThat(redisTemplate.keys("news:list:*")).containsExactlyInAnyOrderElementsOf(allListKeys());
    }

    @Test
    void 새_글_목록이_빈_이벤트는_캐시를_지우지_않는다() {
        long sourceId = insertSource(SourceDomain.NEWS);
        fillListCache();

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of()));

        assertThat(redisTemplate.keys("news:list:*")).containsExactlyInAnyOrderElementsOf(allListKeys());
    }

    @Test
    void 캐시된_실시간_첫_페이지도_새_기사_저장_뒤에는_새_기사를_보여_준다() {
        long sourceId = insertSource(SourceDomain.NEWS);
        LocalDateTime recent = LocalDateTime.now(ZoneId.of("Asia/Seoul"))
                .truncatedTo(ChronoUnit.SECONDS)
                .minusMinutes(10);
        long etoday = insertArticle(sourceId, ETODAY_TITLE, "https://www.etoday.co.kr/news/1", recent);
        List<Long> before = realtimeFirstPageIds(Category.AI);

        eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.of(etoday)));

        assertThat(before).doesNotContain(etoday);
        assertThat(realtimeFirstPageIds(Category.AI)).contains(etoday);
    }

    private void fillListCache() {
        for (String key : allListKeys()) {
            redisTemplate.opsForValue().set(key, "cached");
        }
    }

    private List<String> allListKeys() {
        List<String> keys = new ArrayList<>(listKeys(Block.REALTIME));
        keys.addAll(listKeys(Block.NEWS));
        return keys;
    }

    private List<String> listKeys(Block block) {
        return Arrays.stream(Category.values())
                .map(category -> "news:list:" + category.name() + ":" + block.name())
                .toList();
    }

    private List<Long> realtimeFirstPageIds(Category category) {
        return newsListService.getNews(category, Block.REALTIME, null).items().stream()
                .map(NewsResponse::id)
                .toList();
    }

    private long insertSource(SourceDomain domain) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO source (name, url, domain, format, collect_cron, enabled, created_at, updated_at)
                            VALUES ('테스트 출처', ?, ?, 'RSS_2_0', '0 0 0 * * *', false, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setString(1, "https://example.com/feed/" + UUID.randomUUID());
                    statement.setString(2, domain.name());
                    return statement;
                },
                keyHolder);
        long sourceId = keyHolder.getKey().longValue();
        sourceIds.add(sourceId);
        return sourceId;
    }

    private long insertArticle(long sourceId, String title, String link) {
        return insertArticle(sourceId, title, link, PUBLISHED_AT);
    }

    private long insertArticle(long sourceId, String title, String link, LocalDateTime publishedAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO article (source_id, guid, title, summary, link, published_at, created_at, updated_at)
                            VALUES (?, ?, ?, '요약', ?, ?, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, sourceId);
                    statement.setString(2, UUID.randomUUID().toString());
                    statement.setString(3, title);
                    statement.setString(4, link);
                    statement.setObject(5, publishedAt);
                    return statement;
                },
                keyHolder);
        long articleId = keyHolder.getKey().longValue();
        articleIds.add(articleId);
        return articleId;
    }

    private String publisherOf(long articleId) {
        return jdbcTemplate
                .queryForList("SELECT publisher_name FROM news_article WHERE article_id = ?", String.class, articleId)
                .stream()
                .findFirst()
                .orElse(null);
    }

    private List<String> categoriesOf(long articleId) {
        return jdbcTemplate.queryForList(
                "SELECT category FROM article_category WHERE article_id = ?", String.class, articleId);
    }

    private long tagCountOf(long articleId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM news_tag WHERE article_id = ?", Long.class, articleId);
    }
}
