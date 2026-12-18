package com.readme.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.collect.service.ArticleService;
import com.readme.domain.keyword.service.KeywordService;
import com.readme.domain.news.dto.NewsDataArticle;
import com.readme.domain.news.dto.NewsDataCategoryResult;
import com.readme.domain.news.dto.NewsDataQuery;
import com.readme.domain.news.dto.NewsDataResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsDataSkipReason;
import com.readme.domain.news.enums.NewsDataStopReason;
import com.readme.domain.news.service.NewsListCache;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.dao.DataIntegrityViolationException;

class NewsDataCollectorTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 6, 0);
    private static final ApiCollectContext CONTEXT = new ApiCollectContext(1L, 10L, "https://newsdata.io/api", 200);
    private static final NewsDataProperties PROPERTIES = new NewsDataProperties(
            "ko",
            Map.of(
                    Category.AI, "ai",
                    Category.DEV, "dev",
                    Category.SECURITY, "security",
                    Category.BIGTECH, "bigtech",
                    Category.STARTUP, "startup"));
    private static final NewsDataArticle ARTICLE = article("https://example.com/1", "요약");
    private static final NewsDataArticle NULL_SUMMARY = article("https://example.com/2", null);
    private static final NewsDataArticle TAG_ONLY_SUMMARY = article("https://example.com/3", "<p></p>");
    private static final NewsDataArticle NO_LINK = article(null, "요약");
    private static final NewsDataArticle RSS_SOURCE = article("https://www.etoday.co.kr/news/1", "요약");
    private static final NewsDataArticle KST_PUBLISHED_AT =
            article("https://example.com/4", "요약", "2026-12-09T09:00:00+09:00");

    private final KeywordService keywordService = mock(KeywordService.class);
    private final NewsDataClient newsDataClient = mock(NewsDataClient.class);
    private final NewsDataQuotaGate quotaGate = mock(NewsDataQuotaGate.class);
    private final NewsDataWaiter waiter = mock(NewsDataWaiter.class);
    private final NewsDataArticleSaver articleSaver = mock(NewsDataArticleSaver.class);
    private final ArticleService articleService = mock(ArticleService.class);
    private final NewsListCache newsListCache = mock(NewsListCache.class);
    private final NewsDataFetchWindow fetchWindow =
            new NewsDataFetchWindow(Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));
    private final NewsDataCollector collector = new NewsDataCollector(
            PROPERTIES,
            keywordService,
            newsDataClient,
            quotaGate,
            waiter,
            fetchWindow,
            new NewsDataArticleCleaner(),
            new NewsDataArticleFilter(),
            articleSaver,
            articleService,
            newsListCache);

    @BeforeEach
    void setUp() {
        given(keywordService.findCollectWords(any())).willReturn(List.of("단어"));
        given(quotaGate.acquire(CONTEXT)).willReturn(Optional.empty());
        given(newsDataClient.fetchNews(any(), any())).willReturn(lastPage(1));
        given(articleSaver.save(any(), any())).willReturn(true);
        given(articleService.findSavedGuids(any(), any())).willReturn(Set.of());
        given(articleService.existsByLink(any())).willReturn(false);
    }

    @Test
    void next_page를_따라_받고_null이면_그_카테고리를_끝낸다() {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(page("p2", 2));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p2"))).willReturn(page("p3", 2));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p3"))).willReturn(lastPage(1));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results)
                .containsExactly(
                        result(Category.AI, 3, 5, 5, NewsDataStopReason.NO_NEXT_PAGE),
                        onePage(Category.DEV),
                        onePage(Category.SECURITY),
                        onePage(Category.BIGTECH),
                        onePage(Category.STARTUP));
        verify(newsDataClient).fetchNews(queryFor("ai"), isNull());
        verify(newsDataClient).fetchNews(queryFor("ai"), eq("p2"));
        verify(newsDataClient).fetchNews(queryFor("ai"), eq("p3"));
    }

    @Test
    void 카테고리에서_20크레딧을_쓰면_다음_카테고리로_넘어간다() {
        given(newsDataClient.fetchNews(queryFor("ai"), any())).willReturn(page("next", 1));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results)
                .containsExactly(
                        result(Category.AI, 20, 20, 20, NewsDataStopReason.CATEGORY_CREDIT_EXHAUSTED),
                        onePage(Category.DEV),
                        onePage(Category.SECURITY),
                        onePage(Category.BIGTECH),
                        onePage(Category.STARTUP));
    }

    @Test
    void 하루_크레딧이_다하면_회차를_끝내고_남은_카테고리는_요청하지_않는다() {
        given(quotaGate.acquire(CONTEXT))
                .willReturn(Optional.empty(), Optional.of(NewsDataStopReason.DAILY_CREDIT_EXHAUSTED));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results)
                .containsExactly(
                        onePage(Category.AI), result(Category.DEV, 0, 0, 0, NewsDataStopReason.DAILY_CREDIT_EXHAUSTED));
        verifyNotRequested("dev", "security", "bigtech", "startup");
    }

    @Test
    void 호출_한도_초과_응답이면_15분_기다린_뒤_같은_page로_다시_요청한다() {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(page("p2", 2));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p2")))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_RATE_LIMITED_EXCEPTION))
                .willReturn(lastPage(1));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst()).isEqualTo(result(Category.AI, 3, 3, 3, NewsDataStopReason.NO_NEXT_PAGE));
        assertThat(results).hasSize(5);
        verify(waiter).waitFor(Duration.ofMinutes(15));
        verify(newsDataClient, times(2)).fetchNews(queryFor("ai"), eq("p2"));
    }

    @Test
    void 서버_오류면_그_카테고리만_멈추고_다음_카테고리를_받는다() {
        given(newsDataClient.fetchNews(queryFor("ai"), any()))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_UNAVAILABLE_EXCEPTION));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results)
                .containsExactly(
                        result(Category.AI, 1, 0, 0, NewsDataStopReason.REQUEST_FAILED),
                        onePage(Category.DEV),
                        onePage(Category.SECURITY),
                        onePage(Category.BIGTECH),
                        onePage(Category.STARTUP));
    }

    @Test
    void 인증_실패면_회차를_끝내고_남은_카테고리는_요청하지_않는다() {
        given(newsDataClient.fetchNews(queryFor("ai"), any()))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_UNAUTHORIZED_EXCEPTION));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results).containsExactly(result(Category.AI, 1, 0, 0, NewsDataStopReason.ACCESS_DENIED));
        verifyNotRequested("dev", "security", "bigtech", "startup");
    }

    @ParameterizedTest
    @EnumSource(
            value = ErrorCode.class,
            names = {"NEWSDATA_UNAUTHORIZED_EXCEPTION", "NEWSDATA_FORBIDDEN_EXCEPTION"})
    void 인증_실패로_회차가_멈추면_collect가_예외를_던져_실패로_남게_한다(ErrorCode errorCode) {
        given(newsDataClient.fetchNews(queryFor("ai"), any())).willThrow(new BusinessException(errorCode));

        assertThatThrownBy(() -> collector.collect(CONTEXT))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWSDATA_UNAUTHORIZED_EXCEPTION);
    }

    @Test
    void 카테고리만_멈춘_회차는_collect가_예외를_던지지_않는다() {
        given(newsDataClient.fetchNews(queryFor("ai"), any()))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_UNAVAILABLE_EXCEPTION));

        assertThatCode(() -> collector.collect(CONTEXT)).doesNotThrowAnyException();
    }

    @Test
    void 분류값이_없는_ETC는_요청하지_않는다() {
        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results)
                .extracting(NewsDataCategoryResult::category)
                .containsExactly(Category.AI, Category.DEV, Category.SECURITY, Category.BIGTECH, Category.STARTUP);
        verify(keywordService, never()).findCollectWords(Category.ETC);
        verify(newsDataClient, times(5)).fetchNews(any(), isNull());
    }

    @Test
    void 모든_카테고리_조건에_회차_시작_때_계산한_from_date를_넣는다() {
        collector.collectCategories(CONTEXT);

        verify(newsDataClient, times(5))
                .fetchNews(argThat(query -> query.fromDate().equals(NOW.minusHours(24))), isNull());
    }

    private NewsDataQuery queryFor(String newsDataCategory) {
        return argThat(query -> query != null && query.category().equals(newsDataCategory));
    }

    @Test
    void 한_페이지에서_버린_기사를_이유별로_센다() {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull()))
                .willReturn(pageOf(null, ARTICLE, NULL_SUMMARY, TAG_ONLY_SUMMARY, NO_LINK));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst())
                .isEqualTo(result(
                        Category.AI,
                        1,
                        4,
                        1,
                        NewsDataStopReason.NO_NEXT_PAGE,
                        Map.of(NewsDataSkipReason.NO_SUMMARY, 2, NewsDataSkipReason.INVALID_LINK, 1)));
    }

    @Test
    void 여러_페이지에서_버린_기사는_페이지마다_초기화되지_않고_합쳐진다() {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(pageOf("p2", NULL_SUMMARY, RSS_SOURCE));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p2")))
                .willReturn(pageOf(null, TAG_ONLY_SUMMARY, ARTICLE, RSS_SOURCE));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst())
                .isEqualTo(result(
                        Category.AI,
                        2,
                        5,
                        1,
                        NewsDataStopReason.NO_NEXT_PAGE,
                        Map.of(NewsDataSkipReason.NO_SUMMARY, 2, NewsDataSkipReason.RSS_SOURCE_DOMAIN, 2)));
    }

    @Test
    void 카테고리가_바뀌면_버린_기사_수를_새로_센다() {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(pageOf(null, NULL_SUMMARY, NULL_SUMMARY));
        given(newsDataClient.fetchNews(queryFor("dev"), isNull())).willReturn(pageOf(null, NO_LINK, ARTICLE));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results)
                .containsExactly(
                        result(
                                Category.AI,
                                1,
                                2,
                                0,
                                NewsDataStopReason.NO_NEXT_PAGE,
                                Map.of(NewsDataSkipReason.NO_SUMMARY, 2)),
                        result(
                                Category.DEV,
                                1,
                                2,
                                1,
                                NewsDataStopReason.NO_NEXT_PAGE,
                                Map.of(NewsDataSkipReason.INVALID_LINK, 1)),
                        onePage(Category.SECURITY),
                        onePage(Category.BIGTECH),
                        onePage(Category.STARTUP));
    }

    @Test
    void collect는_여러_카테고리의_RSS_출처_도메인은_중복으로_나머지_이유는_건너뜀으로_합친다() {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull()))
                .willReturn(pageOf(null, RSS_SOURCE, NULL_SUMMARY, ARTICLE));
        given(newsDataClient.fetchNews(queryFor("dev"), isNull()))
                .willReturn(pageOf(null, RSS_SOURCE, NO_LINK, KST_PUBLISHED_AT, TAG_ONLY_SUMMARY));
        given(newsDataClient.fetchNews(queryFor("security"), isNull())).willReturn(pageOf(null, RSS_SOURCE));

        CollectResult result = collector.collect(CONTEXT);

        assertThat(result).isEqualTo(new CollectResult(3, 3, 4));
    }

    @Test
    void collect는_버린_기사가_없으면_중복과_건너뜀이_0이다() {
        assertThat(collector.collect(CONTEXT)).isEqualTo(new CollectResult(5, 0, 0));
    }

    @Test
    void 거르기를_통과한_기사만_저장하러_가고_걸러진_기사는_저장하지_않는다() {
        otherCategoriesEmpty();
        given(newsDataClient.fetchNews(queryFor("ai"), isNull()))
                .willReturn(pageOf(null, fresh("n1"), NULL_SUMMARY, NO_LINK, RSS_SOURCE, KST_PUBLISHED_AT));

        collector.collectCategories(CONTEXT);

        verify(articleSaver).save(eq(CONTEXT.sourceId()), idIs("n1"));
        verify(articleSaver, times(1)).save(any(), any());
    }

    @Test
    void 저장되면_저장_수로_이미_저장된_기사면_중복으로_센다() {
        otherCategoriesEmpty();
        given(articleSaver.save(any(), idIs("old"))).willReturn(false);
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(pageOf(null, fresh("n1"), fresh("old")));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst())
                .isEqualTo(result(
                        Category.AI,
                        1,
                        2,
                        1,
                        NewsDataStopReason.REACHED_SAVED,
                        Map.of(NewsDataSkipReason.ALREADY_SAVED, 1)));
    }

    @Test
    void 이미_저장된_기사를_만난_페이지는_끝까지_처리하고_다음_페이지는_요청하지_않는다() {
        otherCategoriesEmpty();
        given(articleSaver.save(any(), idIs("old"))).willReturn(false);
        given(newsDataClient.fetchNews(queryFor("ai"), isNull()))
                .willReturn(pageOf("p2", fresh("n1"), fresh("old"), fresh("n2")));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst())
                .isEqualTo(result(
                        Category.AI,
                        1,
                        3,
                        2,
                        NewsDataStopReason.REACHED_SAVED,
                        Map.of(NewsDataSkipReason.ALREADY_SAVED, 1)));
        verify(articleSaver).save(any(), idIs("n2"));
        verify(newsDataClient, never()).fetchNews(queryFor("ai"), eq("p2"));
    }

    @Test
    void 이미_저장된_기사를_만나_멈춘_카테고리_다음_카테고리는_계속_받는다() {
        given(articleSaver.save(any(), idIs("old"))).willReturn(false);
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(pageOf("p2", fresh("old")));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results)
                .containsExactly(
                        result(
                                Category.AI,
                                1,
                                1,
                                0,
                                NewsDataStopReason.REACHED_SAVED,
                                Map.of(NewsDataSkipReason.ALREADY_SAVED, 1)),
                        onePage(Category.DEV),
                        onePage(Category.SECURITY),
                        onePage(Category.BIGTECH),
                        onePage(Category.STARTUP));
    }

    @Test
    void 동시_저장으로_guid가_충돌하면_중복으로_세고_그_페이지의_나머지를_처리한_뒤_멈춘다() {
        otherCategoriesEmpty();
        DataIntegrityViolationException conflict = new DataIntegrityViolationException("guid 충돌");
        given(articleSaver.save(any(), idIs("race"))).willThrow(conflict);
        given(articleService.isGuidDuplicate(conflict)).willReturn(true);
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(pageOf("p2", fresh("race"), fresh("n1")));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst())
                .isEqualTo(result(
                        Category.AI,
                        1,
                        2,
                        1,
                        NewsDataStopReason.REACHED_SAVED,
                        Map.of(NewsDataSkipReason.ALREADY_SAVED, 1)));
        verify(newsDataClient, never()).fetchNews(queryFor("ai"), eq("p2"));
    }

    @Test
    void guid가_아닌_제약_조건_충돌이면_예외가_밖으로_나간다() {
        DataIntegrityViolationException conflict = new DataIntegrityViolationException("다른 충돌");
        given(articleSaver.save(any(), any())).willThrow(conflict);
        given(articleService.isGuidDuplicate(conflict)).willReturn(false);

        assertThatThrownBy(() -> collector.collectCategories(CONTEXT)).isSameAs(conflict);
    }

    @Test
    void 기사_저장_중_BusinessException이면_건너뜀으로_세고_다음_기사를_처리한다() {
        otherCategoriesEmpty();
        given(articleSaver.save(any(), idIs("bad")))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_LINK_INVALID_EXCEPTION));
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(pageOf(null, fresh("bad"), fresh("n1")));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst())
                .isEqualTo(result(
                        Category.AI,
                        1,
                        2,
                        1,
                        NewsDataStopReason.NO_NEXT_PAGE,
                        Map.of(NewsDataSkipReason.INVALID_ARTICLE, 1)));
        verify(articleSaver).save(any(), idIs("n1"));
    }

    @Test
    void collect는_저장_수와_중복과_건너뜀을_합친다() {
        otherCategoriesEmpty();
        given(articleSaver.save(any(), idIs("old"))).willReturn(false);
        given(articleSaver.save(any(), idIs("bad")))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_LINK_INVALID_EXCEPTION));
        given(newsDataClient.fetchNews(queryFor("ai"), isNull()))
                .willReturn(pageOf(null, fresh("n1"), fresh("bad"), RSS_SOURCE, NULL_SUMMARY, fresh("old")));
        given(newsDataClient.fetchNews(queryFor("dev"), isNull())).willReturn(pageOf(null, fresh("n2"), fresh("n3")));

        CollectResult result = collector.collect(CONTEXT);

        assertThat(result).isEqualTo(new CollectResult(3, 2, 2));
    }

    @Test
    void 정상_종료면_저장이_0건이어도_뉴스_블록_캐시를_한_번_지운다() {
        otherCategoriesEmpty();

        CollectResult result = collector.collect(CONTEXT);

        assertThat(result).isEqualTo(new CollectResult(0, 0, 0));
        verify(newsListCache, times(1)).evict(Block.NEWS);
    }

    @Test
    void 정상_종료면_저장이_있어도_뉴스_블록_캐시를_한_번만_지운다() {
        CollectResult result = collector.collect(CONTEXT);

        assertThat(result).isEqualTo(new CollectResult(5, 0, 0));
        verify(newsListCache, times(1)).evict(Block.NEWS);
    }

    @Test
    void 앞_카테고리에서_저장한_뒤_접근_거부로_실패해도_캐시를_한_번_지우고_예외는_그대로_나간다() {
        given(newsDataClient.fetchNews(queryFor("dev"), any()))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_UNAUTHORIZED_EXCEPTION));

        assertThatThrownBy(() -> collector.collect(CONTEXT))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWSDATA_UNAUTHORIZED_EXCEPTION);
        verify(articleSaver, times(1)).save(any(), any());
        verify(newsListCache, times(1)).evict(Block.NEWS);
    }

    @Test
    void 저장_중_예상하지_못한_예외가_나도_캐시를_한_번_지우고_그_예외가_그대로_나간다() {
        IllegalStateException failure = new IllegalStateException("DB 연결 실패");
        given(articleSaver.save(any(), any())).willThrow(failure);

        assertThatThrownBy(() -> collector.collect(CONTEXT)).isSameAs(failure);
        verify(newsListCache, times(1)).evict(Block.NEWS);
    }

    @Test
    void 같은_링크가_이미_있으면_저장하지_않고_중복으로_세며_다음_페이지를_계속_요청한다() {
        otherCategoriesEmpty();
        given(articleService.existsByLink("https://example.com/other")).willReturn(true);
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(pageOf("p2", fresh("other"), fresh("n1")));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p2"))).willReturn(pageOf(null, fresh("n2")));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst())
                .isEqualTo(result(
                        Category.AI,
                        2,
                        3,
                        2,
                        NewsDataStopReason.NO_NEXT_PAGE,
                        Map.of(NewsDataSkipReason.SAME_LINK, 1)));
        verify(articleSaver, never()).save(any(), idIs("other"));
        verify(newsDataClient).fetchNews(queryFor("ai"), eq("p2"));
    }

    @Test
    void guid가_이미_저장돼_있으면_링크_확인과_저장을_하지_않고_그_페이지_뒤_멈춘다() {
        otherCategoriesEmpty();
        given(articleService.findSavedGuids(any(), any())).willReturn(Set.of("old"));
        given(newsDataClient.fetchNews(queryFor("ai"), isNull()))
                .willReturn(pageOf("p2", fresh("n1"), fresh("old"), fresh("n2")));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst())
                .isEqualTo(result(
                        Category.AI,
                        1,
                        3,
                        2,
                        NewsDataStopReason.REACHED_SAVED,
                        Map.of(NewsDataSkipReason.ALREADY_SAVED, 1)));
        verify(articleService, never()).existsByLink("https://example.com/old");
        verify(articleSaver, never()).save(any(), idIs("old"));
        verify(newsDataClient, never()).fetchNews(queryFor("ai"), eq("p2"));
    }

    @Test
    void 우리가_예전에_저장한_기사는_같은_링크가_있어도_링크_중복이_아니라_이미_저장됨으로_세고_멈춘다() {
        otherCategoriesEmpty();
        given(articleService.findSavedGuids(any(), any())).willReturn(Set.of("old"));
        given(articleService.existsByLink("https://example.com/old")).willReturn(true);
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(pageOf("p2", fresh("old")));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst())
                .isEqualTo(result(
                        Category.AI,
                        1,
                        1,
                        0,
                        NewsDataStopReason.REACHED_SAVED,
                        Map.of(NewsDataSkipReason.ALREADY_SAVED, 1)));
        verify(newsDataClient, never()).fetchNews(queryFor("ai"), eq("p2"));
    }

    @Test
    void 저장된_guid는_페이지마다_한_번_그_페이지_기사들의_id로_조회한다() {
        otherCategoriesEmpty();
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(pageOf("p2", fresh("n1"), fresh("n2")));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p2"))).willReturn(pageOf(null, fresh("n3")));

        collector.collectCategories(CONTEXT);

        verify(articleService).findSavedGuids(CONTEXT.sourceId(), List.of("n1", "n2"));
        verify(articleService).findSavedGuids(CONTEXT.sourceId(), List.of("n3"));
        verify(articleService, times(6)).findSavedGuids(any(), any());
    }

    @Test
    void collect는_링크_중복을_중복_수에_넣는다() {
        otherCategoriesEmpty();
        given(articleService.existsByLink("https://example.com/other")).willReturn(true);
        given(newsDataClient.fetchNews(queryFor("ai"), isNull()))
                .willReturn(pageOf(null, fresh("n1"), fresh("other"), RSS_SOURCE));

        CollectResult result = collector.collect(CONTEXT);

        assertThat(result).isEqualTo(new CollectResult(1, 2, 0));
    }

    private void otherCategoriesEmpty() {
        given(newsDataClient.fetchNews(any(), any())).willReturn(pageOf(null));
    }

    private NewsDataArticle idIs(String id) {
        return argThat(article -> article != null && article.id().equals(id));
    }

    private void verifyNotRequested(String... newsDataCategories) {
        for (String newsDataCategory : newsDataCategories) {
            verify(newsDataClient, never()).fetchNews(queryFor(newsDataCategory), any());
        }
    }

    private NewsDataCategoryResult result(
            Category category, int usedCredits, int fetchedArticles, int saved, NewsDataStopReason stopReason) {
        return result(category, usedCredits, fetchedArticles, saved, stopReason, Map.of());
    }

    private NewsDataCategoryResult result(
            Category category,
            int usedCredits,
            int fetchedArticles,
            int saved,
            NewsDataStopReason stopReason,
            Map<NewsDataSkipReason, Integer> skipped) {
        return new NewsDataCategoryResult(category, usedCredits, fetchedArticles, saved, stopReason, skipped);
    }

    private NewsDataCategoryResult onePage(Category category) {
        return result(category, 1, 1, 1, NewsDataStopReason.NO_NEXT_PAGE);
    }

    private NewsDataResponse page(String nextPage, int articles) {
        return new NewsDataResponse("success", articles, Collections.nCopies(articles, ARTICLE), nextPage);
    }

    private NewsDataResponse lastPage(int articles) {
        return page(null, articles);
    }

    private NewsDataResponse pageOf(String nextPage, NewsDataArticle... articles) {
        return new NewsDataResponse("success", articles.length, List.of(articles), nextPage);
    }

    private static NewsDataArticle fresh(String id) {
        return new NewsDataArticle(
                id, "제목", "https://example.com/" + id, "요약", "2026-12-09T00:00:00Z", "korean", List.of(), false, null);
    }

    private static NewsDataArticle article(String url, String metaDescription) {
        return article(url, metaDescription, "2026-12-09T00:00:00Z");
    }

    private static NewsDataArticle article(String url, String metaDescription, String publishedAt) {
        return new NewsDataArticle("id", "제목", url, metaDescription, publishedAt, "korean", List.of(), false, null);
    }
}
