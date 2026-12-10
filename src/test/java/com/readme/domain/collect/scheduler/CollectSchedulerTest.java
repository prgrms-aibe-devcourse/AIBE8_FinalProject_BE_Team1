package com.readme.domain.collect.scheduler;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.SourceDomain;
import com.readme.domain.collect.enums.SourceFormat;
import com.readme.domain.collect.enums.TriggerType;
import com.readme.domain.collect.repository.SourceRepository;
import com.readme.domain.collect.service.CollectService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CollectSchedulerTest {

    private static final long NEWSDATA_ID = 1L;
    private static final long RSS_NEWS_ID = 2L;
    private static final long HN_ID = 3L;

    private final SourceRepository sourceRepository = mock(SourceRepository.class);
    private final CollectService collectService = mock(CollectService.class);
    private final CollectScheduler collectScheduler = new CollectScheduler(sourceRepository, collectService);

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
    void 수집_시각이_된_출처가_없으면_수집하지_않는다() {
        collectScheduler.collectDueSources(LocalDateTime.of(2026, 12, 10, 6, 1));

        verify(collectService, after(300).never()).collect(anyLong(), eq(TriggerType.SCHEDULED));
    }

    private static Source source(long id, String collectCron) {
        Source source = new Source(
                "출처 " + id,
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
