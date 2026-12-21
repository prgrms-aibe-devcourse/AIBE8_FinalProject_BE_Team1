package grep.teum.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import grep.teum.domain.collect.service.CollectLogService;
import grep.teum.domain.news.dto.response.NewsCategoryResponse;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsFeed;
import grep.teum.domain.news.service.newsdata.NewsDataCollector;
import grep.teum.global.response.CursorResponse;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@Transactional
class NewsListServiceTest {

    private static final int PAGE_SIZE = 20;
    private static final long SOURCE_ID = 990_145L;
    private static final LocalDateTime NEWS_BASE = LocalDateTime.of(2026, 12, 1, 12, 0);

    @Autowired
    private NewsListService newsListService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private CollectLogService collectLogService;

    private LocalDateTime realtimeBase;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM news_tag");
        jdbcTemplate.update("DELETE FROM article_category");
        jdbcTemplate.update("DELETE FROM news_article");
        redisTemplate.delete(redisTemplate.keys("news:list:*"));
        realtimeBase = LocalDateTime.now(ZoneId.of("Asia/Seoul"))
                .truncatedTo(ChronoUnit.SECONDS)
                .minusHours(1);
        noNewsDataSuccess();
    }

    @Test
    void 대표_기사가_아니거나_다른_카테고리나_다른_블록_기사는_나오지_않는다() {
        long shown = news(NEWS_BASE, Category.AI);
        long alsoDev =
                insert(Block.NEWS, NewsFeed.TECHCRUNCH, NEWS_BASE.minusMinutes(1), true, Category.AI, Category.DEV);
        insert(Block.NEWS, NewsFeed.TECHCRUNCH, NEWS_BASE.plusMinutes(1), false, Category.AI);
        news(NEWS_BASE.plusMinutes(2), Category.DEV);
        insert(Block.REALTIME, NewsFeed.ETODAY, NEWS_BASE.plusMinutes(3), true, Category.AI);

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.NEWS, null);

        assertThat(ids(response)).containsExactly(shown, alsoDev);
    }

    @Test
    void 뉴스_블록은_발행_시각_최신순이고_같은_시각이면_id_큰_순이다() {
        long oldest = news(NEWS_BASE.minusHours(2), Category.AI);
        long sameTimeFirst = news(NEWS_BASE, Category.AI);
        long middle = news(NEWS_BASE.minusHours(1), Category.AI);
        long sameTimeSecond = news(NEWS_BASE, Category.AI);

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.NEWS, null);

        assertThat(ids(response)).containsExactly(sameTimeSecond, sameTimeFirst, middle, oldest);
    }

    @Test
    void 기사가_21개면_20개와_다음_커서를_준다() {
        List<Long> inserted = newsArticles(21);

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.NEWS, null);

        assertThat(ids(response)).containsExactlyElementsOf(inserted.subList(0, PAGE_SIZE));
        assertThat(response.hasNext()).isTrue();
        assertThat(response.nextCursor()).isNotBlank();
    }

    @Test
    void 기사가_20개면_다음_페이지가_없다() {
        newsArticles(20);

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.NEWS, null);

        assertThat(response.items()).hasSize(PAGE_SIZE);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
    }

    @Test
    void 다음_페이지는_같은_발행_시각이_경계에_걸려도_겹치거나_빠지지_않고_이어진다() {
        List<Long> expected = new ArrayList<>();
        for (int group = 0; group < 15; group++) {
            List<Long> sameTime = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                sameTime.add(news(NEWS_BASE.minusMinutes(group), Category.AI));
            }
            expected.addAll(sameTime.reversed());
        }

        List<List<Long>> pages = allPages(Category.AI, Block.NEWS);

        assertThat(pages).extracting(List::size).containsExactly(20, 20, 5);
        assertThat(pages.stream().flatMap(List::stream).toList()).containsExactlyElementsOf(expected);
    }

    @Test
    void 실시간_블록은_이투데이를_먼저_전부_주고_그다음_TechCrunch를_준다() {
        long techCrunchNewer = realtime(NewsFeed.TECHCRUNCH, realtimeBase);
        long etodayOlder = realtime(NewsFeed.ETODAY, realtimeBase.minusMinutes(30));
        long techCrunchOlder = realtime(NewsFeed.TECHCRUNCH, realtimeBase.minusMinutes(40));
        long etodayNewer = realtime(NewsFeed.ETODAY, realtimeBase.minusMinutes(10));

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.REALTIME, null);

        assertThat(ids(response)).containsExactly(etodayNewer, etodayOlder, techCrunchNewer, techCrunchOlder);
    }

    @Test
    void 실시간_블록에서_이투데이가_15개_남으면_이투데이_15개와_TechCrunch_5개를_주고_다음은_TechCrunch_6번째부터다() {
        List<Long> etoday = realtimeArticles(NewsFeed.ETODAY, 35);
        List<Long> techCrunch = realtimeArticles(NewsFeed.TECHCRUNCH, 30);

        List<List<Long>> pages = allPages(Category.AI, Block.REALTIME);

        assertThat(pages).extracting(List::size).containsExactly(20, 20, 20, 5);
        assertThat(pages.get(0)).containsExactlyElementsOf(etoday.subList(0, 20));
        assertThat(pages.get(1)).containsExactlyElementsOf(concat(etoday.subList(20, 35), techCrunch.subList(0, 5)));
        assertThat(pages.get(2)).containsExactlyElementsOf(techCrunch.subList(5, 25));
        assertThat(pages.get(3)).containsExactlyElementsOf(techCrunch.subList(25, 30));
    }

    @Test
    void 실시간_블록에서_이투데이_중간에_끊기면_다음_페이지가_남은_이투데이부터_이어진다() {
        List<Long> etoday = new ArrayList<>();
        for (int i = 0; i < 18; i++) {
            etoday.add(realtime(NewsFeed.ETODAY, realtimeBase.minusMinutes(i)));
        }
        List<Long> sameTime = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            sameTime.add(realtime(NewsFeed.ETODAY, realtimeBase.minusMinutes(30)));
        }
        etoday.addAll(sameTime.reversed());
        List<Long> techCrunch = realtimeArticles(NewsFeed.TECHCRUNCH, 3);

        List<List<Long>> pages = allPages(Category.AI, Block.REALTIME);

        assertThat(pages).extracting(List::size).containsExactly(20, 6);
        assertThat(pages.get(0)).containsExactlyElementsOf(etoday.subList(0, 20));
        assertThat(pages.get(1)).containsExactlyElementsOf(concat(etoday.subList(20, 23), techCrunch));
    }

    @Test
    void 실시간_블록에는_3일보다_오래된_기사가_나오지_않는다() {
        long recent = realtime(NewsFeed.ETODAY, realtimeBase.minusDays(3).plusHours(2));
        realtime(NewsFeed.ETODAY, realtimeBase.minusDays(3).minusHours(1));
        realtime(NewsFeed.TECHCRUNCH, realtimeBase.minusDays(4));

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.REALTIME, null);

        assertThat(ids(response)).containsExactly(recent);
    }

    @Test
    void NewsData_성공_기록이_없으면_실시간_블록에_3일_안의_기사가_모두_나온다() {
        long newest = realtime(NewsFeed.ETODAY, realtimeBase);
        long dayAgo = realtime(NewsFeed.ETODAY, realtimeBase.minusDays(1));
        long twoDaysAgo = realtime(NewsFeed.ETODAY, realtimeBase.minusDays(2));

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.REALTIME, null);

        assertThat(ids(response)).containsExactly(newest, dayAgo, twoDaysAgo);
    }

    @Test
    void NewsData_성공_기록이_있으면_실시간_블록에_그_시각_12시간_전_이후_기사만_나온다() {
        LocalDateTime lastSuccess = realtimeBase;
        newsDataSucceededAt(lastSuccess);
        long afterBaseline =
                realtime(NewsFeed.ETODAY, lastSuccess.minusHours(12).plusMinutes(1));
        realtime(NewsFeed.ETODAY, lastSuccess.minusHours(12).minusMinutes(1));
        realtime(NewsFeed.TECHCRUNCH, lastSuccess.minusDays(2));

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.REALTIME, null);

        assertThat(ids(response)).containsExactly(afterBaseline);
    }

    @Test
    void 뉴스_블록은_NewsData_성공_기록과_상관없이_오래된_기사도_나온다() {
        newsDataSucceededAt(realtimeBase);
        long oldNews = news(NEWS_BASE, Category.AI);

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.NEWS, null);

        assertThat(ids(response)).containsExactly(oldNews);
    }

    @Test
    void 기사가_없으면_빈_목록이고_다음_페이지가_없다() {
        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.NEWS, null);

        assertThat(response.items()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
    }

    @Test
    void 첫_페이지를_부르면_카테고리와_블록_키로_10분_이하_TTL_캐시가_생긴다() {
        news(NEWS_BASE, Category.AI);

        newsListService.getNews(Category.AI, Block.NEWS, null);

        Long ttl = redisTemplate.getExpire("news:list:AI:NEWS", TimeUnit.SECONDS);
        assertThat(redisTemplate.hasKey("news:list:AI:NEWS")).isTrue();
        assertThat(ttl).isPositive().isLessThanOrEqualTo(600L);
    }

    @Test
    void 캐시가_있으면_그_뒤에_넣은_기사는_첫_페이지에_보이지_않는다() {
        long cachedArticle = news(NEWS_BASE, Category.AI);
        newsListService.getNews(Category.AI, Block.NEWS, null);
        news(NEWS_BASE.plusMinutes(1), Category.AI);

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.NEWS, null);

        assertThat(ids(response)).containsExactly(cachedArticle);
    }

    @Test
    void 실시간_블록과_뉴스_블록은_서로_다른_키에_캐시된다() {
        long newsArticle = news(NEWS_BASE, Category.AI);
        long realtimeArticle = realtime(NewsFeed.ETODAY, realtimeBase);

        CursorResponse<NewsResponse> newsBlock = newsListService.getNews(Category.AI, Block.NEWS, null);
        CursorResponse<NewsResponse> realtimeBlock = newsListService.getNews(Category.AI, Block.REALTIME, null);

        assertThat(redisTemplate.keys("news:list:*"))
                .containsExactlyInAnyOrder("news:list:AI:NEWS", "news:list:AI:REALTIME");
        assertThat(ids(newsBlock)).containsExactly(newsArticle);
        assertThat(ids(realtimeBlock)).containsExactly(realtimeArticle);
    }

    @Test
    void 커서가_있는_호출은_캐시_키를_만들지_않는다() {
        newsArticles(21);
        String nextCursor =
                newsListService.getNews(Category.AI, Block.NEWS, null).nextCursor();
        redisTemplate.delete(redisTemplate.keys("news:list:*"));

        newsListService.getNews(Category.AI, Block.NEWS, nextCursor);

        assertThat(redisTemplate.keys("news:list:*")).isEmpty();
    }

    @Test
    void 캐시_값이_깨졌으면_DB_결과를_주고_정상_값으로_덮어쓴다() {
        long articleId = news(NEWS_BASE, Category.AI);
        redisTemplate.opsForValue().set("news:list:AI:NEWS", "{broken");

        CursorResponse<NewsResponse> response = newsListService.getNews(Category.AI, Block.NEWS, null);

        JsonNode stored = jsonMapper.readTree(redisTemplate.opsForValue().get("news:list:AI:NEWS"));
        assertThat(ids(response)).containsExactly(articleId);
        assertThat(stored.get("items").get(0).get("id").asLong()).isEqualTo(articleId);
    }

    @Test
    void 카테고리_목록은_선언_순서대로_6개다() {
        List<NewsCategoryResponse> categories = newsListService.getCategories();

        assertThat(categories)
                .extracting(NewsCategoryResponse::category)
                .containsExactly(
                        Category.AI, Category.DEV, Category.SECURITY, Category.BIGTECH, Category.STARTUP, Category.ETC);
    }

    private void noNewsDataSuccess() {
        given(collectLogService.findLastSuccessStartedAt(NewsDataCollector.COLLECTOR_KEY))
                .willReturn(Optional.empty());
    }

    private void newsDataSucceededAt(LocalDateTime startedAt) {
        given(collectLogService.findLastSuccessStartedAt(NewsDataCollector.COLLECTOR_KEY))
                .willReturn(Optional.of(startedAt));
    }

    private List<Long> newsArticles(int count) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(news(NEWS_BASE.minusMinutes(i), Category.AI));
        }
        return ids;
    }

    private List<Long> realtimeArticles(NewsFeed feed, int count) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(realtime(feed, realtimeBase.minusMinutes(i)));
        }
        return ids;
    }

    private long news(LocalDateTime publishedAt, Category category) {
        return insert(Block.NEWS, NewsFeed.TECHCRUNCH, publishedAt, true, category);
    }

    private long realtime(NewsFeed feed, LocalDateTime publishedAt) {
        return insert(Block.REALTIME, feed, publishedAt, true, Category.AI);
    }

    private long insert(
            Block block, NewsFeed feed, LocalDateTime publishedAt, boolean representative, Category... categories) {
        long articleId = insertArticle(publishedAt);
        jdbcTemplate.update(
                """
                INSERT INTO news_article
                    (article_id, publisher_name, publisher_domain, block, is_representative, published_at,
                     created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, NOW(6), NOW(6))
                """,
                articleId,
                feed.getPublisherName(),
                feed.getPublisherDomain(),
                block.name(),
                representative,
                publishedAt);
        for (Category category : categories) {
            jdbcTemplate.update(
                    "INSERT INTO article_category (article_id, category, created_at, updated_at)"
                            + " VALUES (?, ?, NOW(6), NOW(6))",
                    articleId,
                    category.name());
        }
        return articleId;
    }

    private long insertArticle(LocalDateTime publishedAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO article (source_id, guid, title, summary, link, published_at, created_at, updated_at)
                            VALUES (?, ?, '제목', '요약', 'https://example.com', ?, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, SOURCE_ID);
                    statement.setString(2, UUID.randomUUID().toString());
                    statement.setObject(3, publishedAt);
                    return statement;
                },
                keyHolder);
        return keyHolder.getKey().longValue();
    }

    private List<List<Long>> allPages(Category category, Block block) {
        List<List<Long>> pages = new ArrayList<>();
        String cursor = null;
        CursorResponse<NewsResponse> response;
        do {
            response = newsListService.getNews(category, block, cursor);
            pages.add(ids(response));
            cursor = response.nextCursor();
        } while (response.hasNext());
        return pages;
    }

    private List<Long> ids(CursorResponse<NewsResponse> response) {
        return response.items().stream().map(NewsResponse::id).toList();
    }

    private List<Long> concat(List<Long> first, List<Long> second) {
        List<Long> joined = new ArrayList<>(first);
        joined.addAll(second);
        return joined;
    }
}
