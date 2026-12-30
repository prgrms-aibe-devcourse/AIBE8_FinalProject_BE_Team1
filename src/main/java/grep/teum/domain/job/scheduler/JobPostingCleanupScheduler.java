package grep.teum.domain.job.scheduler;

import grep.teum.domain.job.service.JobPostingService;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 마감 시각이 지난 채용공고를 매일 지운다. (채용공고 정책 POL-JOB-14)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JobPostingCleanupScheduler {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final JobPostingService jobPostingService;

    @Scheduled(cron = "0 0 10 * * *")
    public void deleteExpiredPostings() {
        LocalDateTime cutoff = LocalDateTime.now(SEOUL);
        int deleted = jobPostingService.deleteExpiredPostings(cutoff);
        log.info("마감 지난 채용공고 {}개를 지웠다 cutoff={}", deleted, cutoff);
    }
}
