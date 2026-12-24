package grep.teum.domain.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import grep.teum.domain.job.service.JobPostingService;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class JobPostingCleanupSchedulerTest {

    private final JobPostingService jobPostingService = mock(JobPostingService.class);
    private final JobPostingCleanupScheduler scheduler = new JobPostingCleanupScheduler(jobPostingService);

    @Test
    void 서비스에_서울의_지금_시각을_cutoff로_넘긴다() {
        LocalDateTime before = LocalDateTime.now(ZoneId.of("Asia/Seoul"));

        scheduler.deleteExpiredPostings();

        LocalDateTime after = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(jobPostingService).deleteExpiredPostings(cutoff.capture());
        assertThat(cutoff.getValue()).isBetween(before, after);
    }
}
