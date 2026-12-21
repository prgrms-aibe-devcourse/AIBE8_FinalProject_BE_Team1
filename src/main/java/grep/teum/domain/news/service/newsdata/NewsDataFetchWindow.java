package grep.teum.domain.news.service.newsdata;

import grep.teum.domain.collect.service.CollectLogService;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class NewsDataFetchWindow {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration DELAY = Duration.ofHours(12);
    private static final Duration MARGIN = Duration.ofHours(1);
    private static final Duration FIRST_RUN = Duration.ofHours(24);

    private final CollectLogService collectLogService;
    private final Clock clock;

    @Autowired
    public NewsDataFetchWindow(CollectLogService collectLogService) {
        this(collectLogService, Clock.system(SEOUL));
    }

    NewsDataFetchWindow(CollectLogService collectLogService, Clock clock) {
        this.collectLogService = collectLogService;
        this.clock = clock;
    }

    public LocalDateTime fromDate() {
        return collectLogService
                .findLastSuccessStartedAt(NewsDataCollector.COLLECTOR_KEY)
                .map(localDateTime -> localDateTime.minus(DELAY).minus(MARGIN))
                .orElseGet(() -> LocalDateTime.now(clock).minus(FIRST_RUN));
    }
}
