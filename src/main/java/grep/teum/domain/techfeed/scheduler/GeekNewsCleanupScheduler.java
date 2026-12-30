package grep.teum.domain.techfeed.scheduler;

import grep.teum.domain.techfeed.service.GeekNewsTagService;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 발행 7일이 지난 GeekNews 글과 태그를 매일 지운다. (COLLECT-14)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GeekNewsCleanupScheduler {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration RETENTION = Duration.ofDays(7);

    private final GeekNewsTagService geekNewsTagService;

    @Scheduled(cron = "0 0 10 * * *")
    public void deleteOldArticles() {
        LocalDateTime cutoff = LocalDateTime.now(SEOUL).minus(RETENTION);
        int deleted = geekNewsTagService.deletePublishedBefore(cutoff);
        log.info("발행 7일 지난 GeekNews 글 {}개를 지웠다 cutoff={}", deleted, cutoff);
    }
}
