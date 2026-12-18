package com.readme.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.api.QuotaDecision;
import com.readme.domain.collect.api.QuotaGuard;
import com.readme.domain.collect.api.QuotaStatus;
import com.readme.domain.news.enums.NewsDataStopReason;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class NewsDataQuotaGateTest {

    private static final ApiCollectContext CONTEXT = new ApiCollectContext(1L, 10L, "https://newsdata.io/api", 200);
    private static final LocalDateTime RESET_AT = LocalDateTime.of(2026, 12, 10, 9, 15);
    private static final LocalDateTime TOMORROW = LocalDateTime.of(2026, 12, 11, 0, 0);

    private final QuotaGuard quotaGuard = mock(QuotaGuard.class);
    private final NewsDataWaiter waiter = mock(NewsDataWaiter.class);
    private final NewsDataQuotaGate gate = new NewsDataQuotaGate(quotaGuard, waiter);

    @Test
    void 허락이면_멈출_이유가_없다() {
        givenDecisions(allowed());

        assertThat(gate.acquire(CONTEXT)).isEmpty();
        verifyNoInteractions(waiter);
    }

    @Test
    void 하루_한도를_넘으면_하루_크레딧_소진이다() {
        givenDecisions(dailyExceeded());

        assertThat(gate.acquire(CONTEXT)).contains(NewsDataStopReason.DAILY_CREDIT_EXHAUSTED);
        verifyNoInteractions(waiter);
    }

    @Test
    void 짧은_시간_한도를_넘으면_풀리는_시각까지_한_번_기다린_뒤_허락받는다() {
        givenDecisions(rateExceeded(), allowed());

        assertThat(gate.acquire(CONTEXT)).isEmpty();
        verify(waiter).waitUntil(RESET_AT);
        verifyNoMoreInteractions(waiter);
    }

    @Test
    void 기다린_뒤_하루_한도를_넘으면_하루_크레딧_소진이다() {
        givenDecisions(rateExceeded(), dailyExceeded());

        assertThat(gate.acquire(CONTEXT)).contains(NewsDataStopReason.DAILY_CREDIT_EXHAUSTED);
        verify(waiter).waitUntil(RESET_AT);
        verifyNoMoreInteractions(waiter);
    }

    private void givenDecisions(QuotaDecision first, QuotaDecision... rest) {
        given(quotaGuard.tryAcquire(any(ApiCollectContext.class), anyInt(), any(Duration.class)))
                .willReturn(first, rest);
    }

    private QuotaDecision allowed() {
        return new QuotaDecision(QuotaStatus.ALLOWED, null);
    }

    private QuotaDecision dailyExceeded() {
        return new QuotaDecision(QuotaStatus.DAILY_LIMIT_EXCEEDED, TOMORROW);
    }

    private QuotaDecision rateExceeded() {
        return new QuotaDecision(QuotaStatus.RATE_LIMIT_EXCEEDED, RESET_AT);
    }
}
