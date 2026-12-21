package grep.teum.domain.news.service.newsdata;

import grep.teum.domain.collect.api.ApiCollectContext;
import grep.teum.domain.collect.api.QuotaDecision;
import grep.teum.domain.collect.api.QuotaGuard;
import grep.teum.domain.news.enums.NewsDataStopReason;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NewsDataQuotaGate {

    private static final int RATE_LIMIT = 30;
    private static final Duration RATE_WINDOW = Duration.ofMinutes(15);

    private final QuotaGuard quotaGuard;
    private final NewsDataWaiter waiter;

    public Optional<NewsDataStopReason> acquire(ApiCollectContext context) {
        while (true) {

            QuotaDecision decision = quotaGuard.tryAcquire(context, RATE_LIMIT, RATE_WINDOW);

            switch (decision.status()) {
                case ALLOWED -> {
                    return Optional.empty();
                }
                case DAILY_LIMIT_EXCEEDED -> {
                    return Optional.of(NewsDataStopReason.DAILY_CREDIT_EXHAUSTED);
                }
                case RATE_LIMIT_EXCEEDED -> waiter.waitUntil(decision.resetAt());
            }
        }
    }
}
