package grep.teum.domain.keyword.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.keyword.dto.SubscribeResult;
import grep.teum.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import grep.teum.domain.keyword.dto.response.MySubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.news.dto.NewsArticleCreateResult;
import grep.teum.domain.news.dto.NewsArticleCreateResult.Status;
import grep.teum.domain.news.dto.RssNewsItem;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsFeed;
import grep.teum.domain.news.service.NewsArticleService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class CustomKeywordSubscriptionTest {

    private static final long MEMBER_ID = 990_301L;
    private static final long OTHER_MEMBER_ID = 990_302L;
    private static final long SOURCE_ID = 990_449L;
    private static final long RECENT_ID = 990_449_001L;
    private static final long OLD_ID = 990_449_002L;
    private static final long UNRELATED_ID = 990_449_003L;
    private static final long NEW_ID = 990_449_004L;
    private static final String WORD = "붉은두루미";
    private static final int LIMIT = 10;
    private static final LocalDateTime NOW = LocalDateTime.now(ZoneId.of("Asia/Seoul"));

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private KeywordService keywordService;

    @Autowired
    private NewsArticleService newsArticleService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        deleteTestRows();
        insertNews(RECENT_ID, "붉은 두루미 돌아왔다", NOW.minusDays(2));
        insertNews(OLD_ID, "붉은두루미 떠났다", NOW.minusDays(4));
        insertNews(UNRELATED_ID, "오늘의 날씨", NOW.minusDays(1));
    }

    @AfterEach
    void tearDown() {
        deleteTestRows();
    }

    @Test
    void 새_단어를_구독하면_등록되고_최근_3일_기사에만_태그가_붙는다() {
        SubscribeResult result = subscriptionService.subscribe(MEMBER_ID, " 붉은 두루미 ");

        assertThat(result.created()).isTrue();
        assertThat(result.word()).isEqualTo("붉은 두루미");
        assertThat(taggedArticleIds(result.keywordId())).containsExactly(RECENT_ID);
        assertThat(subscriptionService.getMySubscriptions(MEMBER_ID).subscriptions())
                .containsExactly(new SubscriptionItem(result.keywordId(), "붉은 두루미", null, true));
    }

    @Test
    void 등록한_뒤_들어온_기사에는_태그가_붙고_카테고리와_이투데이_거르기는_그대로다() {
        Long keywordId = subscriptionService.subscribe(MEMBER_ID, WORD).keywordId();
        insertArticle(NEW_ID, "붉은두루미와 클로드", NOW);

        NewsArticleCreateResult onlyUserWord =
                newsArticleService.createNewsArticle(NewsFeed.ETODAY, item(NEW_ID, "붉은두루미 소식"));
        NewsArticleCreateResult withSystemWord =
                newsArticleService.createNewsArticle(NewsFeed.ETODAY, item(NEW_ID, "붉은두루미와 클로드"));

        assertThat(onlyUserWord.status()).isEqualTo(Status.EXCLUDED);
        assertThat(withSystemWord.status()).isEqualTo(Status.SAVED);
        assertThat(withSystemWord.categories()).containsExactly(Category.AI);
        assertThat(taggedArticleIds(keywordId)).containsExactly(RECENT_ID, NEW_ID);
    }

    @ParameterizedTest
    @CsvSource({
        "가, KEYWORD_LENGTH_INVALID_EXCEPTION",
        "가 , KEYWORD_LENGTH_INVALID_EXCEPTION",
        "가나다라마바사아자차카타파하가나다라마바사, KEYWORD_LENGTH_INVALID_EXCEPTION",
        "2026, KEYWORD_LETTER_REQUIRED_EXCEPTION",
        "!@#$, KEYWORD_LETTER_REQUIRED_EXCEPTION",
        "20-26, KEYWORD_LETTER_REQUIRED_EXCEPTION"
    })
    void 등록할_수_없는_단어는_이유를_주고_저장하지_않는다(String word, ErrorCode errorCode) {
        int before = userKeywordCount();

        assertThatThrownBy(() -> subscriptionService.subscribe(MEMBER_ID, word))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(errorCode);
        assertThat(userKeywordCount()).isEqualTo(before);
    }

    @Test
    void 열_개를_구독한_회원이_새_단어를_쓰면_단어와_태그도_남지_않는다() {
        keywordService.getKeywordFile().stream()
                .flatMap(file -> file.keywords().stream())
                .limit(LIMIT)
                .forEach(keyword -> subscriptionService.subscribe(MEMBER_ID, keyword.word()));

        assertThatThrownBy(() -> subscriptionService.subscribe(MEMBER_ID, WORD))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
        assertThat(keywordRows()).isZero();
        assertThat(tagCountOf(RECENT_ID)).isZero();
        assertThat(keywordService.match(WORD, "").keywordIds()).isEmpty();
    }

    @RepeatedTest(10)
    void 두_회원이_같은_새_단어를_동시에_구독하면_둘_다_성공하고_키워드는_하나다() throws Exception {
        List<Long> memberIds = List.of(MEMBER_ID, OTHER_MEMBER_ID);
        CountDownLatch start = new CountDownLatch(1);
        List<SubscribeResult> results = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(memberIds.size())) {
            List<Future<SubscribeResult>> futures = memberIds.stream()
                    .map(memberId -> executor.submit(() -> {
                        start.await();
                        return subscriptionService.subscribe(memberId, WORD);
                    }))
                    .toList();
            start.countDown();
            for (Future<SubscribeResult> future : futures) {
                results.add(future.get(10, TimeUnit.SECONDS));
            }
        }

        assertThat(results).allMatch(SubscribeResult::created);
        assertThat(results)
                .extracting(SubscribeResult::keywordId)
                .containsOnly(results.getFirst().keywordId());
        assertThat(keywordRows()).isEqualTo(1);
        assertThat(taggedArticleIds(results.getFirst().keywordId())).containsExactly(RECENT_ID);
        assertThat(keywordService.match(WORD, "").keywordIds())
                .containsExactly(results.getFirst().keywordId());
    }

    @Test
    void 다른_회원이_등록한_단어를_구독하면_같은_키워드를_쓴다() {
        Long keywordId = subscriptionService.subscribe(MEMBER_ID, WORD).keywordId();

        SubscribeResult result = subscriptionService.subscribe(OTHER_MEMBER_ID, WORD);

        assertThat(result.keywordId()).isEqualTo(keywordId);
        assertThat(result.created()).isTrue();
        assertThat(keywordRows()).isEqualTo(1);
    }

    @Test
    void 직접_쓴_단어는_공개_키워드_파일과_다른_회원_목록에_보이지_않는다() {
        Long keywordId = subscriptionService.subscribe(MEMBER_ID, WORD).keywordId();

        assertThat(keywordService.getKeywordFile())
                .flatExtracting(file -> file.keywords())
                .extracting(KeywordItem::keywordId)
                .isNotEmpty()
                .doesNotContain(keywordId);
        assertThat(subscriptionService.getMySubscriptions(OTHER_MEMBER_ID).subscriptions())
                .isEmpty();
    }

    @Test
    void 구독자가_없어져도_단어와_태그는_남는다() {
        Long keywordId = subscriptionService.subscribe(MEMBER_ID, WORD).keywordId();

        subscriptionService.unsubscribe(MEMBER_ID, keywordId);

        assertThat(keywordRows()).isEqualTo(1);
        assertThat(taggedArticleIds(keywordId)).containsExactly(RECENT_ID);
    }

    private static RssNewsItem item(long articleId, String title) {
        return new RssNewsItem(articleId, title, "", NOW);
    }

    private void insertNews(long articleId, String title, LocalDateTime publishedAt) {
        insertArticle(articleId, title, publishedAt);
        jdbcTemplate.update("""
                INSERT INTO news_article (article_id, publisher_name, publisher_domain, block, is_representative,
                                          published_at, created_at, updated_at)
                VALUES (?, '테스트', 'example.com', 'NEWS', true, ?, NOW(), NOW())""", articleId, publishedAt);
    }

    private void insertArticle(long articleId, String title, LocalDateTime publishedAt) {
        jdbcTemplate.update("""
                INSERT INTO article (id, source_id, guid, title, link, summary, published_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'https://example.com', '', ?, NOW(), NOW())""", articleId, SOURCE_ID, "test-" + articleId, title, publishedAt);
    }

    private List<Long> taggedArticleIds(Long keywordId) {
        return jdbcTemplate.queryForList(
                "SELECT article_id FROM news_tag WHERE keyword_id = ? ORDER BY article_id", Long.class, keywordId);
    }

    private int tagCountOf(long articleId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM news_tag WHERE article_id = ?", Integer.class, articleId);
    }

    private int keywordRows() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM keyword WHERE normalized_word = ?", Integer.class, WORD);
    }

    private int userKeywordCount() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM keyword WHERE origin = 'USER'", Integer.class);
    }

    private void deleteTestRows() {
        jdbcTemplate.update("DELETE FROM subscription WHERE member_id IN (?, ?)", MEMBER_ID, OTHER_MEMBER_ID);
        jdbcTemplate.update("DELETE FROM subscription_count WHERE member_id IN (?, ?)", MEMBER_ID, OTHER_MEMBER_ID);
        List<Long> events = jdbcTemplate.queryForList(
                "SELECT event_id FROM news_article WHERE article_id BETWEEN ? AND ? AND event_id IS NOT NULL",
                Long.class,
                RECENT_ID,
                NEW_ID);
        jdbcTemplate.update("DELETE FROM news_tag WHERE article_id BETWEEN ? AND ?", RECENT_ID, NEW_ID);
        jdbcTemplate.update(
                "DELETE FROM news_tag WHERE keyword_id IN (SELECT id FROM keyword WHERE normalized_word = ?)", WORD);
        jdbcTemplate.update("DELETE FROM article_category WHERE article_id BETWEEN ? AND ?", RECENT_ID, NEW_ID);
        jdbcTemplate.update("DELETE FROM news_article WHERE article_id BETWEEN ? AND ?", RECENT_ID, NEW_ID);
        events.forEach(eventId -> jdbcTemplate.update(
                "DELETE FROM news_event WHERE id = ? AND NOT EXISTS (SELECT 1 FROM news_article WHERE event_id = ?)",
                eventId,
                eventId));
        jdbcTemplate.update("DELETE FROM article WHERE source_id = ?", SOURCE_ID);
        jdbcTemplate.update("DELETE FROM keyword WHERE normalized_word = ?", WORD);
        keywordService.loadMatcher();
    }
}
