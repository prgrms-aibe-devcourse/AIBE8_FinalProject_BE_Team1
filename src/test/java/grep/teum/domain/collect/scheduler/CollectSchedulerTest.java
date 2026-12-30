package grep.teum.domain.collect.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.CollectStatus;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.enums.SourceFormat;
import grep.teum.domain.collect.enums.TriggerType;
import grep.teum.domain.collect.repository.CollectLogRepository;
import grep.teum.domain.collect.repository.SourceRepository;
import grep.teum.domain.collect.service.CollectService;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CollectSchedulerTest {

    private static final long NEWSDATA_ID = 1L;
    private static final long RSS_NEWS_ID = 2L;
    private static final long HN_ID = 3L;

    private final SourceRepository sourceRepository = mock(SourceRepository.class);
    private final CollectLogRepository collectLogRepository = mock(CollectLogRepository.class);
    private final CollectService collectService = mock(CollectService.class);
    private final CollectScheduler collectScheduler =
            new CollectScheduler(sourceRepository, collectLogRepository, collectService);

    @BeforeEach
    void setUp() {
        given(sourceRepository.findAllByEnabledTrue())
                .willReturn(List.of(
                        source(NEWSDATA_ID, "0 0 6,18 * * *"),
                        source(RSS_NEWS_ID, "0 */5 * * * *"),
                        source(HN_ID, "0 */30 * * * *")));
    }

    @AfterEach
    void tearDown() {
        collectScheduler.shutdown();
    }

    @Test
    void 정각에는_수집_시각이_된_출처를_모두_SCHEDULED로_수집한다() {
        collectScheduler.collectDueSources(LocalDateTime.of(2026, 12, 10, 6, 0));

        verify(collectService, timeout(1000)).collect(NEWSDATA_ID, TriggerType.SCHEDULED);
        verify(collectService, timeout(1000)).collect(RSS_NEWS_ID, TriggerType.SCHEDULED);
        verify(collectService, timeout(1000)).collect(HN_ID, TriggerType.SCHEDULED);
    }

    @Test
    void 수집_시각이_된_출처만_수집한다() {
        collectScheduler.collectDueSources(LocalDateTime.of(2026, 12, 10, 6, 5));

        verify(collectService, timeout(1000)).collect(RSS_NEWS_ID, TriggerType.SCHEDULED);
        verify(collectService, after(300).never()).collect(eq(NEWSDATA_ID), eq(TriggerType.SCHEDULED));
        verify(collectService, never()).collect(eq(HN_ID), eq(TriggerType.SCHEDULED));
    }

    @Test
    void 서버가_꺼진_동안_수집_시각이_지난_출처는_켜질_때_한_번_수집한다() {
        lastStartedAt(NEWSDATA_ID, LocalDateTime.of(2026, 12, 9, 18, 0));
        lastStartedAt(HN_ID, LocalDateTime.of(2026, 12, 10, 5, 30));

        collectScheduler.collectMissedSources(LocalDateTime.of(2026, 12, 10, 6, 20));

        verify(collectService, after(300).times(1)).collect(NEWSDATA_ID, TriggerType.SCHEDULED);
        verify(collectService, times(1)).collect(HN_ID, TriggerType.SCHEDULED);
    }

    @Test
    void 전날_저녁과_당일_아침_수집을_모두_놓쳐도_켜질_때_한_번만_수집한다() {
        given(sourceRepository.findAllByEnabledTrue()).willReturn(List.of(source(NEWSDATA_ID, "0 0 7,19 * * *")));
        lastStartedAt(NEWSDATA_ID, LocalDateTime.of(2026, 12, 9, 9, 0));

        collectScheduler.collectMissedSources(LocalDateTime.of(2026, 12, 10, 9, 0));

        verify(collectService, after(300).times(1)).collect(NEWSDATA_ID, TriggerType.SCHEDULED);
    }

    @Test
    void 마지막_수집_뒤_수집_시각이_아직_안_된_출처는_켜질_때_수집하지_않는다() {
        lastStartedAt(RSS_NEWS_ID, LocalDateTime.of(2026, 12, 10, 6, 18));

        collectScheduler.collectMissedSources(LocalDateTime.of(2026, 12, 10, 6, 20));

        verify(collectService, after(300).never()).collect(eq(RSS_NEWS_ID), eq(TriggerType.SCHEDULED));
    }

    @Test
    void 수집_기록이_없는_출처는_켜질_때_수집하지_않는다() {
        collectScheduler.collectMissedSources(LocalDateTime.of(2026, 12, 10, 6, 20));

        verify(collectService, after(300).never()).collect(anyLong(), eq(TriggerType.SCHEDULED));
    }

    @Test
    void 서버가_꺼져_RUNNING으로_남은_기록은_켜질_때_FAILED로_바꾼다() {
        // given
        CollectLog interrupted =
                new CollectLog(RSS_NEWS_ID, TriggerType.SCHEDULED, LocalDateTime.of(2026, 12, 10, 6, 0));
        given(collectLogRepository.findAllByStatus(CollectStatus.RUNNING)).willReturn(List.of(interrupted));

        // when
        collectScheduler.failInterruptedCollects();

        // then
        assertThat(interrupted.getStatus()).isEqualTo(CollectStatus.FAILED);
        assertThat(interrupted.getErrorMessage()).isEqualTo(ErrorCode.COLLECT_INTERRUPTED_EXCEPTION.getMessage());
        assertThat(interrupted.getFinishedAt()).isNotNull();
        verify(collectLogRepository).saveAll(List.of(interrupted));
    }

    private void lastStartedAt(long sourceId, LocalDateTime startedAt) {
        given(collectLogRepository.findFirstBySourceIdOrderByStartedAtDesc(sourceId))
                .willReturn(Optional.of(new CollectLog(sourceId, TriggerType.SCHEDULED, startedAt)));
    }

    private static Source source(long id, String collectCron) {
        Source source = new Source(
                "출처 " + id,
                null,
                "https://example.com/" + id,
                SourceFormat.RSS_2_0,
                SourceDomain.NEWS,
                collectCron,
                null,
                null,
                Source.DEFAULT_SUMMARY_MAX_LENGTH);
        ReflectionTestUtils.setField(source, "id", id);
        return source;
    }
}
