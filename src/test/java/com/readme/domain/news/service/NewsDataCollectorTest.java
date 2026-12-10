package com.readme.domain.news.service;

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
import com.readme.domain.keyword.service.KeywordService;
import com.readme.domain.news.dto.NewsDataArticle;
import com.readme.domain.news.dto.NewsDataCategoryResult;
import com.readme.domain.news.dto.NewsDataQuery;
import com.readme.domain.news.dto.NewsDataResponse;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsDataStopReason;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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
    private static final NewsDataArticle ARTICLE =
            new NewsDataArticle("id", "제목", "https://example.com/1", null, null, "korean", List.of(), false, null);

    private final KeywordService keywordService = mock(KeywordService.class);
    private final NewsDataClient newsDataClient = mock(NewsDataClient.class);
    private final NewsDataQuotaGate quotaGate = mock(NewsDataQuotaGate.class);
    private final NewsDataWaiter waiter = mock(NewsDataWaiter.class);
    private final NewsDataFetchWindow fetchWindow =
            new NewsDataFetchWindow(Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));
    private final NewsDataCollector collector =
            new NewsDataCollector(PROPERTIES, keywordService, newsDataClient, quotaGate, waiter, fetchWindow);

    @BeforeEach
    void setUp() {
        given(keywordService.findCollectWords(any())).willReturn(List.of("단어"));
        given(quotaGate.acquire(CONTEXT)).willReturn(Optional.empty());
        given(newsDataClient.fetchNews(any(), any())).willReturn(lastPage(1));
    }

    @Test
    void next_page를_따라_받고_null이면_그_카테고리를_끝낸다() {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(page("p2", 2));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p2"))).willReturn(page("p3", 2));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p3"))).willReturn(lastPage(1));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results)
                .containsExactly(
                        result(Category.AI, 3, 5, NewsDataStopReason.NO_NEXT_PAGE),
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
                        result(Category.AI, 20, 20, NewsDataStopReason.CATEGORY_CREDIT_EXHAUSTED),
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
                        onePage(Category.AI), result(Category.DEV, 0, 0, NewsDataStopReason.DAILY_CREDIT_EXHAUSTED));
        verifyNotRequested("dev", "security", "bigtech", "startup");
    }

    @Test
    void 호출_한도_초과_응답이면_15분_기다린_뒤_같은_page로_다시_요청한다() {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(page("p2", 2));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p2")))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_RATE_LIMITED_EXCEPTION))
                .willReturn(lastPage(1));

        List<NewsDataCategoryResult> results = collector.collectCategories(CONTEXT);

        assertThat(results.getFirst()).isEqualTo(result(Category.AI, 3, 3, NewsDataStopReason.NO_NEXT_PAGE));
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
                        result(Category.AI, 1, 0, NewsDataStopReason.REQUEST_FAILED),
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

        assertThat(results).containsExactly(result(Category.AI, 1, 0, NewsDataStopReason.ACCESS_DENIED));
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

    private void verifyNotRequested(String... newsDataCategories) {
        for (String newsDataCategory : newsDataCategories) {
            verify(newsDataClient, never()).fetchNews(queryFor(newsDataCategory), any());
        }
    }

    private NewsDataCategoryResult result(
            Category category, int usedCredits, int fetchedArticles, NewsDataStopReason stopReason) {
        return new NewsDataCategoryResult(category, usedCredits, fetchedArticles, stopReason);
    }

    private NewsDataCategoryResult onePage(Category category) {
        return result(category, 1, 1, NewsDataStopReason.NO_NEXT_PAGE);
    }

    private NewsDataResponse page(String nextPage, int articles) {
        return new NewsDataResponse("success", articles, Collections.nCopies(articles, ARTICLE), nextPage);
    }

    private NewsDataResponse lastPage(int articles) {
        return page(null, articles);
    }
}
