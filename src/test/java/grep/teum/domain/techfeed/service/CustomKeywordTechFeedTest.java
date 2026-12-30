package grep.teum.domain.techfeed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.collect.service.SourceService;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.techfeed.dto.CollectedHnItem;
import grep.teum.domain.techfeed.dto.TechFeedSubscribeResult;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.techfeed.dto.response.TechFeedSubscribedBlockResponse;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class CustomKeywordTechFeedTest {

    private static final long MEMBER_ID = 990_453L;
    private static final long OTHER_MEMBER_ID = 990_454L;
    private static final long FIRST_ARTICLE_ID = 990_453_000L;
    private static final long LAST_ARTICLE_ID = 990_453_999L;
    private static final long OLD_ARTICLE_ID = 990_453_900L;
    private static final long NEW_ARTICLE_ID = 990_453_901L;
    private static final long HN_ID = 990_453_001L;
    private static final long NEW_HN_ID = 990_453_002L;
    private static final int MORE_THAN_ONE_PAGE = 101;
    private static final int LIMIT = 10;
    private static final String WORD = "bluecranezz";
    private static final LocalDateTime NOW = LocalDateTime.now(ZoneId.of("Asia/Seoul"));

    @Autowired
    private TechFeedSubscriptionService techFeedSubscriptionService;

    @Autowired
    private HnItemService hnItemService;

    @Autowired
    private GeekNewsTagService geekNewsTagService;

    @Autowired
    private KeywordService keywordService;

    @Autowired
    private SourceService sourceService;

    @Autowired
    private ArticleService articleService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        deleteTestRows();
        hnItemService.createItems(List.of(), List.of(hnItem(HN_ID, "Show HN: BlueCraneZZ")));
        LongStream.range(FIRST_ARTICLE_ID, FIRST_ARTICLE_ID + MORE_THAN_ONE_PAGE)
                .forEach(articleId -> insertGeekNews(articleId, "BlueCraneZZ 공개", NOW.minusDays(6)));
        insertGeekNews(OLD_ARTICLE_ID, "BlueCraneZZ 예고", NOW.minusDays(8));
    }

    @AfterEach
    void tearDown() {
        deleteTestRows();
    }

    @Test
    void 새_단어를_구독하면_저장된_HN_글과_최근_7일_GeekNews_글에_태그가_붙고_목록과_블록에_나온다() {
        TechFeedSubscribeResult result = techFeedSubscriptionService.subscribe(MEMBER_ID, WORD);

        assertThat(result.created()).isTrue();
        assertThat(hnTagCount(result.keywordId())).isEqualTo(1);
        assertThat(geekNewsTagCount(result.keywordId())).isEqualTo(MORE_THAN_ONE_PAGE);
        assertThat(techFeedSubscriptionService.getMySubscriptions(MEMBER_ID).subscriptions())
                .containsExactly(new SubscriptionItem(result.keywordId(), WORD, true));
        assertThat(techFeedSubscriptionService.getSubscribedBlocks(MEMBER_ID))
                .singleElement()
                .extracting(TechFeedSubscribedBlockResponse::word, TechFeedSubscribedBlockResponse::totalCount)
                .containsExactly(WORD, MORE_THAN_ONE_PAGE + 1L);
        assertThat(techFeedSubscriptionService
                        .getMySubscriptions(OTHER_MEMBER_ID)
                        .subscriptions())
                .isEmpty();
    }

    @Test
    void 등록한_뒤_들어온_글에도_태그가_붙는다() {
        Long keywordId = techFeedSubscriptionService.subscribe(MEMBER_ID, WORD).keywordId();
        insertGeekNews(NEW_ARTICLE_ID, "BlueCraneZZ 2.0", NOW);
        List<ArticleContent> newArticles = articleService.findArticleContents(List.of(NEW_ARTICLE_ID));

        hnItemService.createItems(List.of(), List.of(hnItem(NEW_HN_ID, "BlueCraneZZ 2.0")));
        geekNewsTagService.createTags(newArticles);

        assertThat(hnTagCount(keywordId)).isEqualTo(2);
        assertThat(geekNewsTagCount(keywordId)).isEqualTo(MORE_THAN_ONE_PAGE + 1);
    }

    @Test
    void 별칭으로_써도_원래_키워드를_구독한다() {
        TechFeedSubscribeResult result = techFeedSubscriptionService.subscribe(MEMBER_ID, "앤스로픽");

        assertThat(result.word()).isEqualTo("앤트로픽");
        assertThat(techFeedSubscriptionService.getMySubscriptions(MEMBER_ID).subscriptions())
                .containsExactly(new SubscriptionItem(result.keywordId(), "앤트로픽", false));
    }

    @Test
    void 열_개를_구독한_회원이_새_단어를_쓰면_단어와_태그도_남지_않는다() {
        keywordService.getKeywordFile().stream()
                .flatMap(file -> file.keywords().stream())
                .limit(LIMIT)
                .forEach(keyword -> techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word()));

        assertThatThrownBy(() -> techFeedSubscriptionService.subscribe(MEMBER_ID, WORD))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);

        assertThat(count("SELECT COUNT(*) FROM keyword WHERE normalized_word = ?", WORD))
                .isZero();
        assertThat(count(
                        "SELECT COUNT(*) FROM geeknews_tag WHERE article_id BETWEEN ? AND ?",
                        FIRST_ARTICLE_ID,
                        LAST_ARTICLE_ID))
                .isZero();
    }

    private static CollectedHnItem hnItem(long hnId, String title) {
        return new CollectedHnItem(hnId, title, "https://example.com", NOW);
    }

    private void insertGeekNews(long articleId, String title, LocalDateTime publishedAt) {
        Long sourceId = sourceService.findSourceIdByName("GeekNews").orElseThrow();
        jdbcTemplate.update("""
                INSERT INTO article (id, source_id, guid, title, link, summary, published_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'https://example.com', '', ?, NOW(), NOW())""", articleId, sourceId, "test-" + articleId, title, publishedAt);
    }

    private int hnTagCount(Long keywordId) {
        return count("SELECT COUNT(*) FROM hn_item_tag WHERE keyword_id = ?", keywordId);
    }

    private int geekNewsTagCount(Long keywordId) {
        return count("SELECT COUNT(*) FROM geeknews_tag WHERE keyword_id = ?", keywordId);
    }

    private int count(String sql, Object... args) {
        return jdbcTemplate.queryForObject(sql, Integer.class, args);
    }

    private void deleteTestRows() {
        jdbcTemplate.update("DELETE FROM tech_feed_subscription WHERE member_id IN (?, ?)", MEMBER_ID, OTHER_MEMBER_ID);
        jdbcTemplate.update(
                "DELETE FROM hn_item_tag WHERE hn_item_id IN (SELECT id FROM hn_item WHERE hn_id IN (?, ?))",
                HN_ID,
                NEW_HN_ID);
        jdbcTemplate.update("DELETE FROM hn_item WHERE hn_id IN (?, ?)", HN_ID, NEW_HN_ID);
        jdbcTemplate.update(
                "DELETE FROM geeknews_tag WHERE article_id BETWEEN ? AND ?", FIRST_ARTICLE_ID, LAST_ARTICLE_ID);
        jdbcTemplate.update("DELETE FROM article WHERE id BETWEEN ? AND ?", FIRST_ARTICLE_ID, LAST_ARTICLE_ID);
        jdbcTemplate.update("DELETE FROM keyword WHERE normalized_word = ?", WORD);
        keywordService.loadMatcher();
    }
}
