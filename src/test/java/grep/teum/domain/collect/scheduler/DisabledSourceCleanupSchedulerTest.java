package grep.teum.domain.collect.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import grep.teum.domain.collect.service.SourceService;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class DisabledSourceCleanupSchedulerTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SourceService sourceService = mock(SourceService.class);
    private final DisabledSourceCleanupScheduler scheduler = new DisabledSourceCleanupScheduler(sourceService);

    @Test
    void 지금부터_3일_전보다_먼저_끈_기술_블로그를_지운다() {
        // given
        LocalDateTime before = LocalDateTime.now(SEOUL).minusDays(3);

        // when
        scheduler.deleteDisabledTechBlogs();

        // then
        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(sourceService).deleteTechBlogsDisabledBefore(cutoff.capture());
        assertThat(cutoff.getValue()).isBetween(before, LocalDateTime.now(SEOUL).minusDays(3));
    }
}
