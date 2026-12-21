package grep.teum.domain.news.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.service.NewsCleanupService;
import grep.teum.domain.news.service.NewsListCache;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class NewsCleanupSchedulerTest {

    private final NewsCleanupService newsCleanupService = mock(NewsCleanupService.class);
    private final NewsListCache newsListCache = mock(NewsListCache.class);
    private final NewsCleanupScheduler scheduler = new NewsCleanupScheduler(newsCleanupService, newsListCache);

    @Test
    void 서비스에_지금부터_3일_전을_cutoff로_넘긴다() {
        LocalDateTime before = LocalDateTime.now(ZoneId.of("Asia/Seoul")).minusDays(3);

        scheduler.deleteOldNews();

        LocalDateTime after = LocalDateTime.now(ZoneId.of("Asia/Seoul")).minusDays(3);
        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(newsCleanupService).deletePublishedBefore(cutoff.capture());
        assertThat(cutoff.getValue()).isBetween(before, after);
        assertThat(Duration.between(before, after)).isLessThan(Duration.ofSeconds(5));
    }

    @Test
    void 서비스가_끝난_뒤에_실시간과_뉴스_블록_캐시를_한_번씩_지운다() {
        scheduler.deleteOldNews();

        InOrder order = inOrder(newsCleanupService, newsListCache);
        order.verify(newsCleanupService).deletePublishedBefore(any());
        order.verify(newsListCache).evict(Block.REALTIME);
        order.verify(newsListCache).evict(Block.NEWS);
        order.verifyNoMoreInteractions();
    }

    @Test
    void 서비스가_실패하면_캐시를_지우지_않고_예외가_그대로_나간다() {
        IllegalStateException failure = new IllegalStateException("정리 실패");
        given(newsCleanupService.deletePublishedBefore(any())).willThrow(failure);

        assertThatThrownBy(scheduler::deleteOldNews).isSameAs(failure);

        verifyNoInteractions(newsListCache);
    }
}
