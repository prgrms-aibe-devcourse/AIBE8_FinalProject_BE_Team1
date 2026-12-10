package com.readme.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.readme.domain.news.dto.NewsDataQuery;
import com.readme.domain.news.dto.NewsDataResponse;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsDataStopReason;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class NewsDataCollectorTest {

    private static final ApiCollectContext CONTEXT = new ApiCollectContext(1L, 10L, "https://newsdata.io/api", 200);
    private static final NewsDataProperties PROPERTIES = new NewsDataProperties(
            "ko",
            Map.of(
                    Category.AI, "ai",
                    Category.DEV, "dev",
                    Category.SECURITY, "security",
                    Category.BIGTECH, "bigtech",
                    Category.STARTUP, "startup"));

    private final KeywordService keywordService = mock(KeywordService.class);
    private final NewsDataClient newsDataClient = mock(NewsDataClient.class);
    private final NewsDataQuotaGate quotaGate = mock(NewsDataQuotaGate.class);
    private final NewsDataWaiter waiter = mock(NewsDataWaiter.class);
    private final NewsDataCollector collector =
            new NewsDataCollector(PROPERTIES, keywordService, newsDataClient, quotaGate, waiter);

    @BeforeEach
    void setUp() {
        given(keywordService.findCollectWords(any())).willReturn(List.of("단어"));
        given(quotaGate.acquire(CONTEXT)).willReturn(Optional.empty());
        given(newsDataClient.fetchNews(any(), any())).willReturn(lastPage());
    }

    @Test
    void next_page를_따라_받고_null이면_그_카테고리를_끝낸다(CapturedOutput output) {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(page("p2"));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p2"))).willReturn(page("p3"));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p3"))).willReturn(lastPage());

        collector.collect(CONTEXT);

        verify(newsDataClient).fetchNews(queryFor("ai"), isNull());
        verify(newsDataClient).fetchNews(queryFor("ai"), eq("p2"));
        verify(newsDataClient).fetchNews(queryFor("ai"), eq("p3"));
        verify(newsDataClient, times(3)).fetchNews(queryFor("ai"), any());
        verify(newsDataClient).fetchNews(queryFor("dev"), isNull());
        assertThat(output).contains(stopLog(Category.AI, NewsDataStopReason.NO_NEXT_PAGE));
    }

    @Test
    void 카테고리에서_20크레딧을_쓰면_다음_카테고리로_넘어간다(CapturedOutput output) {
        given(newsDataClient.fetchNews(queryFor("ai"), any())).willReturn(page("next"));

        collector.collect(CONTEXT);

        verify(newsDataClient, times(20)).fetchNews(queryFor("ai"), any());
        verify(newsDataClient).fetchNews(queryFor("dev"), isNull());
        assertThat(output).contains(stopLog(Category.AI, NewsDataStopReason.CATEGORY_CREDIT_EXHAUSTED));
    }

    @Test
    void 하루_크레딧이_다하면_회차를_끝내고_남은_카테고리는_요청하지_않는다(CapturedOutput output) {
        given(quotaGate.acquire(CONTEXT))
                .willReturn(Optional.empty(), Optional.of(NewsDataStopReason.DAILY_CREDIT_EXHAUSTED));

        collector.collect(CONTEXT);

        verify(newsDataClient).fetchNews(queryFor("ai"), isNull());
        verifyNotRequested("dev", "security", "bigtech", "startup");
        assertThat(output).contains(stopLog(Category.DEV, NewsDataStopReason.DAILY_CREDIT_EXHAUSTED));
    }

    @Test
    void 호출_한도_초과_응답이면_15분_기다린_뒤_같은_page로_다시_요청한다() {
        given(newsDataClient.fetchNews(queryFor("ai"), isNull())).willReturn(page("p2"));
        given(newsDataClient.fetchNews(queryFor("ai"), eq("p2")))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_RATE_LIMITED_EXCEPTION))
                .willReturn(lastPage());

        collector.collect(CONTEXT);

        verify(waiter).waitFor(Duration.ofMinutes(15));
        verify(newsDataClient, times(2)).fetchNews(queryFor("ai"), eq("p2"));
        verify(newsDataClient).fetchNews(queryFor("dev"), isNull());
    }

    @Test
    void 서버_오류면_그_카테고리만_멈추고_다음_카테고리를_받는다(CapturedOutput output) {
        given(newsDataClient.fetchNews(queryFor("ai"), any()))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_UNAVAILABLE_EXCEPTION));

        collector.collect(CONTEXT);

        verify(newsDataClient, times(1)).fetchNews(queryFor("ai"), any());
        verify(newsDataClient).fetchNews(queryFor("dev"), isNull());
        verify(newsDataClient).fetchNews(queryFor("startup"), isNull());
        assertThat(output).contains(stopLog(Category.AI, NewsDataStopReason.REQUEST_FAILED));
    }

    @Test
    void 인증_실패면_회차를_끝내고_남은_카테고리는_요청하지_않는다(CapturedOutput output) {
        given(newsDataClient.fetchNews(queryFor("ai"), any()))
                .willThrow(new BusinessException(ErrorCode.NEWSDATA_UNAUTHORIZED_EXCEPTION));

        collector.collect(CONTEXT);

        verify(newsDataClient, times(1)).fetchNews(queryFor("ai"), any());
        verifyNotRequested("dev", "security", "bigtech", "startup");
        assertThat(output).contains(stopLog(Category.AI, NewsDataStopReason.ACCESS_DENIED));
    }

    @Test
    void 분류값이_없는_ETC는_요청하지_않는다() {
        collector.collect(CONTEXT);

        verify(keywordService, never()).findCollectWords(Category.ETC);
        verify(newsDataClient, times(5)).fetchNews(any(), isNull());
    }

    private NewsDataQuery queryFor(String newsDataCategory) {
        return argThat(query -> query != null && query.category().equals(newsDataCategory));
    }

    private void verifyNotRequested(String... newsDataCategories) {
        for (String newsDataCategory : newsDataCategories) {
            verify(newsDataClient, never()).fetchNews(queryFor(newsDataCategory), any());
        }
    }

    private String stopLog(Category category, NewsDataStopReason reason) {
        return "category=" + category + ", reason=" + reason;
    }

    private NewsDataResponse page(String nextPage) {
        return new NewsDataResponse("success", 1, List.of(), nextPage);
    }

    private NewsDataResponse lastPage() {
        return page(null);
    }
}
