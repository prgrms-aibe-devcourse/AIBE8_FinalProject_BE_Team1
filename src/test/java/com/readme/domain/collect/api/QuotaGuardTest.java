package com.readme.domain.collect.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

@SpringBootTest
class QuotaGuardTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Autowired
    private QuotaGuard quotaGuard;

    @Autowired
    private StringRedisTemplate redisTemplate;

    // 다른 데이터와 겹치지 않게 큰 임의 값을 출처 id로 쓴다
    private final long sourceId = ThreadLocalRandom.current().nextLong(1_000_000_000L, Long.MAX_VALUE);

    @AfterEach
    void deleteKeys() {
        redisTemplate.delete("quota:" + sourceId + ":" + LocalDate.now(SEOUL));
        redisTemplate.delete("quota:" + sourceId + ":rate");
    }

    @Test
    void 하루_한도_안이면_허락하고_오늘_호출_수를_센다() {
        ApiCollectContext context = context(2);

        assertThat(quotaGuard.tryAcquire(context).status()).isEqualTo(QuotaStatus.ALLOWED);
        assertThat(quotaGuard.tryAcquire(context).status()).isEqualTo(QuotaStatus.ALLOWED);
        assertThat(quotaGuard.todayCount(sourceId)).isEqualTo(2);
    }

    @Test
    void 하루_한도에_닿으면_다음_날_0시를_알려주고_호출_수를_올리지_않는다() {
        ApiCollectContext context = context(1);
        quotaGuard.tryAcquire(context);

        QuotaDecision decision = quotaGuard.tryAcquire(context);

        assertThat(decision.status()).isEqualTo(QuotaStatus.DAILY_LIMIT_EXCEEDED);
        assertThat(decision.resetAt())
                .isEqualTo(LocalDate.now(SEOUL).plusDays(1).atStartOfDay());
        assertThat(quotaGuard.todayCount(sourceId)).isEqualTo(1);
    }

    @Test
    void 하루_한도가_null이면_막지_않는다() {
        ApiCollectContext context = context(null);

        for (int i = 0; i < 5; i++) {
            assertThat(quotaGuard.tryAcquire(context).allowed()).isTrue();
        }
    }

    @Test
    void 짧은_시간_한도에_닿으면_풀리는_시각을_알려주고_호출_수를_올리지_않는다() {
        ApiCollectContext context = context(100);
        Duration ratePeriod = Duration.ofMinutes(15);
        quotaGuard.tryAcquire(context, 2, ratePeriod);
        quotaGuard.tryAcquire(context, 2, ratePeriod);

        QuotaDecision decision = quotaGuard.tryAcquire(context, 2, ratePeriod);

        assertThat(decision.status()).isEqualTo(QuotaStatus.RATE_LIMIT_EXCEEDED);
        assertThat(decision.resetAt())
                .isAfter(LocalDateTime.now(SEOUL))
                .isBeforeOrEqualTo(LocalDateTime.now(SEOUL).plus(ratePeriod));
        assertThat(quotaGuard.todayCount(sourceId)).isEqualTo(2);
    }

    @Test
    void 두_한도에_모두_닿으면_하루_한도를_알려준다() {
        ApiCollectContext context = context(1);
        quotaGuard.tryAcquire(context, 1, Duration.ofMinutes(15));

        QuotaDecision decision = quotaGuard.tryAcquire(context, 1, Duration.ofMinutes(15));

        assertThat(decision.status()).isEqualTo(QuotaStatus.DAILY_LIMIT_EXCEEDED);
    }

    private ApiCollectContext context(Integer dailyLimit) {
        return new ApiCollectContext(sourceId, 1L, "https://example.com/api", dailyLimit);
    }
}
