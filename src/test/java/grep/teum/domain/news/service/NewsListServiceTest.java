package grep.teum.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import grep.teum.domain.collect.service.CollectLogService;
import grep.teum.domain.keyword.dto.response.MySubscriptionsResponse;
import grep.teum.domain.keyword.dto.response.MySubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.keyword.service.SubscriptionService;
import grep.teum.domain.news.dto.response.NewsCategoryResponse;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.dto.response.NewsSubscribedBlockResponse;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsFeed;
import grep.teum.domain.news.service.newsdata.NewsDataCollector;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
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
    private static final int BLOCK_SIZE = 5;
    private static final long SOURCE_ID = 990_145L;
    private static final LocalDateTime NEWS_BASE = LocalDateTime.of(2026, 12, 1, 12, 0);
    private static final long MEMBER_ID = 990_252L;
    private static final long KEYWORD_A = 990_901L;
    private static final long KEYWORD_B = 990_902L;
    private static final long KEYWORD_C = 990_903L;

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

    @MockitoBean
    private SubscriptionService subscriptionService;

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
    void 구독_목록은_실시간과_뉴스_블록_기사가_섞여_발행_시각_최신순으로_나온다() {
        subscribe(KEYWORD_A);
        long newsOldest = tag(news(NEWS_BASE.minusHours(2), Category.AI), KEYWORD_A);
        long realtimeNewest = tag(realtime(NewsFeed.ETODAY, NEWS_BASE), KEYWORD_A);
        long newsMiddle = tag(news(NEWS_BASE.minusHours(1), Category.DEV), KEYWORD_A);
        long realtimeMiddle = tag(realtime(NewsFeed.TECHCRUNCH, NEWS_BASE.minusMinutes(30)), KEYWORD_A);

        CursorResponse<NewsResponse> response = newsListService.getSubscribedNews(MEMBER_ID, null);

        assertThat(ids(response)).containsExactly(realtimeNewest, realtimeMiddle, newsMiddle, newsOldest);
    }

    @Test
    void 구독_목록에서_구독한_키워드_두_개에_걸린_기사는_한_번만_나온다() {
        subscribe(KEYWORD_A, KEYWORD_B);
        long both = tag(news(NEWS_BASE, Category.AI), KEYWORD_A, KEYWORD_B);
        long onlyB = tag(news(NEWS_BASE.minusMinutes(1), Category.AI), KEYWORD_B);

        CursorResponse<NewsResponse> response = newsListService.getSubscribedNews(MEMBER_ID, null);

        assertThat(ids(response)).containsExactly(both, onlyB);
    }

    @Test
    void 구독_목록에_구독하지_않은_키워드만_붙은_기사와_태그_없는_기사는_나오지_않는다() {
        subscribe(KEYWORD_A);
        long subscribed = tag(news(NEWS_BASE, Category.AI), KEYWORD_A);
        tag(news(NEWS_BASE.plusMinutes(1), Category.AI), KEYWORD_C);
        news(NEWS_BASE.plusMinutes(2), Category.AI);

        CursorResponse<NewsResponse> response = newsListService.getSubscribedNews(MEMBER_ID, null);

        assertThat(ids(response)).containsExactly(subscribed);
    }

    @Test
    void 구독_목록에_대표가_아닌_기사는_나오지_않는다() {
        subscribe(KEYWORD_A);
        long representative = tag(news(NEWS_BASE, Category.AI), KEYWORD_A);
        tag(insert(Block.NEWS, NewsFeed.TECHCRUNCH, NEWS_BASE.plusMinutes(1), false, Category.AI), KEYWORD_A);

        CursorResponse<NewsResponse> response = newsListService.getSubscribedNews(MEMBER_ID, null);

        assertThat(ids(response)).containsExactly(representative);
    }

    @Test
    void 구독_목록에는_NewsData_성공_기록이_있어도_실시간_기준선보다_오래된_실시간_기사가_나온다() {
        subscribe(KEYWORD_A);
        newsDataSucceededAt(realtimeBase);
        long recent = tag(realtime(NewsFeed.ETODAY, realtimeBase), KEYWORD_A);
        long beforeBaseline = tag(realtime(NewsFeed.ETODAY, realtimeBase.minusDays(2)), KEYWORD_A);

        CursorResponse<NewsResponse> realtimeBlock = newsListService.getNews(Category.AI, Block.REALTIME, null);
        CursorResponse<NewsResponse> response = newsListService.getSubscribedNews(MEMBER_ID, null);

        assertThat(ids(realtimeBlock)).containsExactly(recent);
        assertThat(ids(response)).containsExactly(recent, beforeBaseline);
    }

    @Test
    void 구독_목록이_21개면_20개와_다음_커서를_주고_그_커서로_남은_기사가_이어진다() {
        subscribe(KEYWORD_A);
        List<Long> expected = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            Block block = i % 2 == 0 ? Block.NEWS : Block.REALTIME;
            NewsFeed feed = block == Block.NEWS ? NewsFeed.TECHCRUNCH : NewsFeed.ETODAY;
            expected.add(tag(insert(block, feed, NEWS_BASE.minusMinutes(i), true, Category.AI), KEYWORD_A));
        }

        CursorResponse<NewsResponse> first = newsListService.getSubscribedNews(MEMBER_ID, null);
        CursorResponse<NewsResponse> second = newsListService.getSubscribedNews(MEMBER_ID, first.nextCursor());

        assertThat(ids(first)).containsExactlyElementsOf(expected.subList(0, PAGE_SIZE));
        assertThat(first.hasNext()).isTrue();
        assertThat(first.nextCursor()).isNotBlank();
        assertThat(ids(second)).containsExactly(expected.get(PAGE_SIZE));
        assertThat(second.hasNext()).isFalse();
        assertThat(second.nextCursor()).isNull();
    }

    @Test
    void 구독_목록에서_발행_시각이_같으면_id_큰_순이고_페이지_경계에서_겹치거나_빠지지_않는다() {
        subscribe(KEYWORD_A);
        List<Long> sameTime = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            sameTime.add(tag(news(NEWS_BASE, Category.AI), KEYWORD_A));
        }
        List<Long> expected = sameTime.reversed();

        CursorResponse<NewsResponse> first = newsListService.getSubscribedNews(MEMBER_ID, null);
        CursorResponse<NewsResponse> second = newsListService.getSubscribedNews(MEMBER_ID, first.nextCursor());

        assertThat(ids(first)).containsExactlyElementsOf(expected.subList(0, PAGE_SIZE));
        assertThat(ids(second)).containsExactlyElementsOf(expected.subList(PAGE_SIZE, 25));
        assertThat(second.hasNext()).isFalse();
    }

    @Test
    void 구독이_없으면_빈_목록이고_다음_페이지가_없다() {
        given(subscriptionService.findSubscribedKeywordIds(MEMBER_ID)).willReturn(List.of());
        tag(news(NEWS_BASE, Category.AI), KEYWORD_A);

        CursorResponse<NewsResponse> response = newsListService.getSubscribedNews(MEMBER_ID, null);

        assertThat(response.items()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
    }

    @Test
    void 블록은_구독_목록_순서대로_키워드_id와_단어를_담아_나온다() {
        subscribeInOrder(KEYWORD_C, KEYWORD_A, KEYWORD_B);

        List<NewsSubscribedBlockResponse> blocks = newsListService.getSubscribedBlocks(MEMBER_ID);

        assertThat(blocks)
                .extracting(NewsSubscribedBlockResponse::keywordId)
                .containsExactly(KEYWORD_C, KEYWORD_A, KEYWORD_B);
        assertThat(blocks)
                .extracting(NewsSubscribedBlockResponse::word)
                .containsExactly(word(KEYWORD_C), word(KEYWORD_A), word(KEYWORD_B));
    }

    @Test
    void 블록마다_대표_기사가_발행_시각_최신순으로_최대_5개_나온다() {
        subscribeInOrder(KEYWORD_A);
        List<Long> expected = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            Block block = i % 2 == 0 ? Block.NEWS : Block.REALTIME;
            NewsFeed feed = block == Block.NEWS ? NewsFeed.TECHCRUNCH : NewsFeed.ETODAY;
            expected.add(tag(insert(block, feed, NEWS_BASE.minusMinutes(i), true, Category.AI), KEYWORD_A));
        }

        NewsSubscribedBlockResponse block =
                newsListService.getSubscribedBlocks(MEMBER_ID).getFirst();

        assertThat(blockIds(block)).containsExactlyElementsOf(expected.subList(0, BLOCK_SIZE));
        assertThat(block.totalCount()).isEqualTo(7);
    }

    @Test
    void 블록에서_사건에_묶여_대표가_아닌_기사는_기사에도_totalCount에도_들어가지_않는다() {
        subscribeInOrder(KEYWORD_A);
        long newer = tag(news(NEWS_BASE.minusMinutes(1), Category.AI), KEYWORD_A);
        long older = tag(news(NEWS_BASE.minusMinutes(2), Category.AI), KEYWORD_A);
        tag(insert(Block.NEWS, NewsFeed.TECHCRUNCH, NEWS_BASE, false, Category.AI), KEYWORD_A);
        tag(insert(Block.NEWS, NewsFeed.TECHCRUNCH, NEWS_BASE.plusMinutes(1), false, Category.AI), KEYWORD_A);

        NewsSubscribedBlockResponse block =
                newsListService.getSubscribedBlocks(MEMBER_ID).getFirst();

        assertThat(blockIds(block)).containsExactly(newer, older);
        assertThat(block.totalCount()).isEqualTo(2);
    }

    @Test
    void 블록의_totalCount는_키워드별_목록을_끝까지_받았을_때의_기사_수와_같다() {
        subscribeInOrder(KEYWORD_A);
        for (int i = 0; i < 23; i++) {
            tag(news(NEWS_BASE.minusMinutes(i), Category.AI), KEYWORD_A);
        }
        for (int i = 0; i < 4; i++) {
            tag(insert(Block.NEWS, NewsFeed.TECHCRUNCH, NEWS_BASE.minusMinutes(i), false, Category.AI), KEYWORD_A);
        }
        tag(news(NEWS_BASE, Category.AI), KEYWORD_B);

        NewsSubscribedBlockResponse block =
                newsListService.getSubscribedBlocks(MEMBER_ID).getFirst();
        List<Long> all =
                allKeywordPages(KEYWORD_A).stream().flatMap(List::stream).toList();

        assertThat(all).doesNotHaveDuplicates();
        assertThat(block.totalCount()).isEqualTo(23).isEqualTo(all.size());
    }

    @Test
    void 블록에서_구독한_키워드_두_개에_걸린_기사는_두_블록에_다_나온다() {
        subscribeInOrder(KEYWORD_A, KEYWORD_B);
        long both = tag(news(NEWS_BASE, Category.AI), KEYWORD_A, KEYWORD_B);
        long onlyA = tag(news(NEWS_BASE.minusMinutes(1), Category.AI), KEYWORD_A);

        List<NewsSubscribedBlockResponse> blocks = newsListService.getSubscribedBlocks(MEMBER_ID);

        assertThat(blockIds(blocks.get(0))).containsExactly(both, onlyA);
        assertThat(blocks.get(0).totalCount()).isEqualTo(2);
        assertThat(blockIds(blocks.get(1))).containsExactly(both);
        assertThat(blocks.get(1).totalCount()).isEqualTo(1);
    }

    @Test
    void 블록은_구독이_없으면_빈_배열이다() {
        subscribeInOrder();
        tag(news(NEWS_BASE, Category.AI), KEYWORD_A);

        assertThat(newsListService.getSubscribedBlocks(MEMBER_ID)).isEmpty();
    }

    @Test
    void 기사가_없는_키워드도_totalCount_0과_빈_기사로_블록이_나온다() {
        subscribeInOrder(KEYWORD_A, KEYWORD_B);
        tag(news(NEWS_BASE, Category.AI), KEYWORD_A);

        List<NewsSubscribedBlockResponse> blocks = newsListService.getSubscribedBlocks(MEMBER_ID);

        assertThat(blocks).hasSize(2);
        assertThat(blocks.get(1).keywordId()).isEqualTo(KEYWORD_B);
        assertThat(blocks.get(1).totalCount()).isZero();
        assertThat(blocks.get(1).articles()).isEmpty();
    }

    @Test
    void 키워드별_목록이_21개_이상이면_20개와_다음_커서를_주고_그_커서로_나머지가_겹치거나_빠지지_않고_이어진다() {
        subscribeInOrder(KEYWORD_A, KEYWORD_B);
        List<Long> expected = new ArrayList<>();
        for (int i = 0; i < 23; i++) {
            Block block = i % 2 == 0 ? Block.NEWS : Block.REALTIME;
            NewsFeed feed = block == Block.NEWS ? NewsFeed.TECHCRUNCH : NewsFeed.ETODAY;
            expected.add(tag(insert(block, feed, NEWS_BASE.minusMinutes(i), true, Category.AI), KEYWORD_A));
        }
        tag(news(NEWS_BASE.plusMinutes(1), Category.AI), KEYWORD_B);

        CursorResponse<NewsResponse> first = newsListService.getKeywordNews(MEMBER_ID, KEYWORD_A, null);
        CursorResponse<NewsResponse> second = newsListService.getKeywordNews(MEMBER_ID, KEYWORD_A, first.nextCursor());

        assertThat(ids(first)).containsExactlyElementsOf(expected.subList(0, PAGE_SIZE));
        assertThat(first.hasNext()).isTrue();
        assertThat(first.nextCursor()).isNotBlank();
        assertThat(ids(second)).containsExactlyElementsOf(expected.subList(PAGE_SIZE, 23));
        assertThat(second.hasNext()).isFalse();
        assertThat(second.nextCursor()).isNull();
    }

    @Test
    void 키워드별_목록에서_발행_시각이_같으면_id_큰_순이고_페이지_경계에서_겹치거나_빠지지_않는다() {
        subscribeInOrder(KEYWORD_A);
        List<Long> sameTime = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            sameTime.add(tag(news(NEWS_BASE, Category.AI), KEYWORD_A));
        }
        List<Long> expected = sameTime.reversed();

        CursorResponse<NewsResponse> first = newsListService.getKeywordNews(MEMBER_ID, KEYWORD_A, null);
        CursorResponse<NewsResponse> second = newsListService.getKeywordNews(MEMBER_ID, KEYWORD_A, first.nextCursor());

        assertThat(ids(first)).containsExactlyElementsOf(expected.subList(0, PAGE_SIZE));
        assertThat(ids(second)).containsExactlyElementsOf(expected.subList(PAGE_SIZE, 25));
        assertThat(second.hasNext()).isFalse();
    }

    @Test
    void 블록의_기사_5개는_키워드별_목록_첫_페이지의_앞_5개와_같다() {
        subscribeInOrder(KEYWORD_A);
        for (int i = 0; i < 8; i++) {
            tag(news(NEWS_BASE.minusMinutes(i % 3), Category.AI), KEYWORD_A);
        }

        NewsSubscribedBlockResponse block =
                newsListService.getSubscribedBlocks(MEMBER_ID).getFirst();
        CursorResponse<NewsResponse> first = newsListService.getKeywordNews(MEMBER_ID, KEYWORD_A, null);

        assertThat(block.articles()).hasSize(BLOCK_SIZE);
        assertThat(block.articles()).containsExactlyElementsOf(first.items().subList(0, BLOCK_SIZE));
    }

    @Test
    void 키워드별_목록은_구독하지_않은_키워드면_SUBSCRIPTION_NOT_FOUND_EXCEPTION() {
        subscribeInOrder(KEYWORD_A);
        tag(news(NEWS_BASE, Category.AI), KEYWORD_C);

        assertThatThrownBy(() -> newsListService.getKeywordNews(MEMBER_ID, KEYWORD_C, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SUBSCRIPTION_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 키워드별_목록은_구독하지_않은_키워드여도_틀린_커서면_NEWS_INVALID_CURSOR_EXCEPTION이_먼저_난다() {
        subscribeInOrder(KEYWORD_A);

        assertThatThrownBy(() -> newsListService.getKeywordNews(MEMBER_ID, KEYWORD_C, "@@broken@@"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWS_INVALID_CURSOR_EXCEPTION);
        verify(subscriptionService, never()).isSubscribed(MEMBER_ID, KEYWORD_C);
    }

    @Test
    void 카테고리_목록은_선언_순서대로_6개다() {
        List<NewsCategoryResponse> categories = newsListService.getCategories();

        assertThat(categories)
                .extracting(NewsCategoryResponse::category)
                .containsExactly(
                        Category.AI, Category.DEV, Category.SECURITY, Category.BIGTECH, Category.STARTUP, Category.ETC);
    }

    private void subscribe(Long... keywordIds) {
        given(subscriptionService.findSubscribedKeywordIds(MEMBER_ID)).willReturn(List.of(keywordIds));
    }

    private void subscribeInOrder(Long... keywordIds) {
        List<SubscriptionItem> items = Arrays.stream(keywordIds)
                .map(keywordId -> new SubscriptionItem(keywordId, word(keywordId), Category.AI, false))
                .toList();
        given(subscriptionService.getMySubscriptions(MEMBER_ID)).willReturn(new MySubscriptionsResponse(10, items));
        given(subscriptionService.isSubscribed(eq(MEMBER_ID), anyLong()))
                .willAnswer(invocation -> List.of(keywordIds).contains(invocation.getArgument(1, Long.class)));
    }

    private String word(Long keywordId) {
        return "키워드" + keywordId;
    }

    private List<Long> blockIds(NewsSubscribedBlockResponse block) {
        return block.articles().stream().map(NewsResponse::id).toList();
    }

    private List<List<Long>> allKeywordPages(Long keywordId) {
        List<List<Long>> pages = new ArrayList<>();
        String cursor = null;
        CursorResponse<NewsResponse> response;
        do {
            response = newsListService.getKeywordNews(MEMBER_ID, keywordId, cursor);
            pages.add(ids(response));
            cursor = response.nextCursor();
        } while (response.hasNext());
        return pages;
    }

    private long tag(long articleId, long... keywordIds) {
        for (long keywordId : keywordIds) {
            jdbcTemplate.update(
                    "INSERT INTO news_tag (article_id, keyword_id, created_at, updated_at)"
                            + " VALUES (?, ?, NOW(6), NOW(6))",
                    articleId,
                    keywordId);
        }
        return articleId;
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
