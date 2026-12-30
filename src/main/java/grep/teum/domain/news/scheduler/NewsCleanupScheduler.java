package grep.teum.domain.news.scheduler;

import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.service.NewsCleanupService;
import grep.teum.domain.news.service.NewsListCache;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NewsCleanupScheduler {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration RETENTION = Duration.ofDays(3);

    private final NewsCleanupService newsCleanupService;
    private final NewsListCache newsListCache;

    @Scheduled(cron = "0 0 10 * * *")
    public void deleteOldNews() {
        LocalDateTime cutoff = LocalDateTime.now(SEOUL).minus(RETENTION);
        int deleted = newsCleanupService.deletePublishedBefore(cutoff);
        newsListCache.evict(Block.REALTIME);
        newsListCache.evict(Block.NEWS);
        log.info("발행 3일 지난 뉴스 글 {}개를 지웠다 cutoff={}", deleted, cutoff);
    }
}
