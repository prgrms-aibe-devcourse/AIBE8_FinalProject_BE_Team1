package com.readme.domain.news.service.newsdata;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class NewsDataFetchWindow {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration DELAY = Duration.ofHours(12);
    private static final Duration MARGIN = Duration.ofHours(1);
    private static final Duration FIRST_RUN = Duration.ofHours(24);

    private final Clock clock;

    public NewsDataFetchWindow() {
        this(Clock.system(SEOUL));
    }

    NewsDataFetchWindow(Clock clock) {
        this.clock = clock;
    }

    public LocalDateTime fromDate(Optional<LocalDateTime> lastSuccessStartedAt) {
        return lastSuccessStartedAt
                .map(localDateTime -> localDateTime.minus(DELAY).minus(MARGIN))
                .orElseGet(() -> LocalDateTime.now(clock).minus(FIRST_RUN));
    }
}
