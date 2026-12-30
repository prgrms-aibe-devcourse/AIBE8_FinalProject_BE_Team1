package grep.teum.domain.collect.scheduler;

import grep.teum.domain.collect.service.SourceService;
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
public class DisabledSourceCleanupScheduler {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration RETENTION = Duration.ofDays(3);

    private final SourceService sourceService;

    @Scheduled(cron = "0 0 10 * * *")
    public void deleteDisabledTechBlogs() {
        LocalDateTime cutoff = LocalDateTime.now(SEOUL).minus(RETENTION);
        int deleted = sourceService.deleteTechBlogsDisabledBefore(cutoff);
        log.info("끈 지 3일 지난 기술 블로그 출처 {}개를 지웠다 cutoff={}", deleted, cutoff);
    }
}
