package com.readme.domain.collect.scheduler;

import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.TriggerType;
import com.readme.domain.collect.repository.CollectLogRepository;
import com.readme.domain.collect.repository.SourceRepository;
import com.readme.domain.collect.service.CollectService;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "readme.collect.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class CollectScheduler {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int THREAD_COUNT = 4;

    private final SourceRepository sourceRepository;
    private final CollectLogRepository collectLogRepository;
    private final CollectService collectService;
    private final ExecutorService executor = Executors.newFixedThreadPool(
            THREAD_COUNT, Thread.ofPlatform().name("collect-", 0).factory());

    @Scheduled(cron = "0 * * * * *")
    public void collectDueSources() {
        collectDueSources(LocalDateTime.now(SEOUL).truncatedTo(ChronoUnit.MINUTES));
    }

    void collectDueSources(LocalDateTime minute) {
        for (Source source : sourceRepository.findAllByEnabledTrue())
            if (isDue(source, minute)) executor.execute(() -> collect(source.getId()));
    }

    private boolean isDue(Source source, LocalDateTime minute) {
        LocalDateTime next = CronExpression.parse(source.getCollectCron()).next(minute.minusNanos(1));
        return next != null && next.isBefore(minute.plusMinutes(1));
    }

    @EventListener(ApplicationReadyEvent.class)
    public void collectMissedSources() {
        collectMissedSources(LocalDateTime.now(SEOUL));
    }

    void collectMissedSources(LocalDateTime now) {
        for (Source source : sourceRepository.findAllByEnabledTrue())
            if (isMissed(source, now)) executor.execute(() -> collect(source.getId()));
    }

    private boolean isMissed(Source source, LocalDateTime now) {
        return collectLogRepository
                .findFirstBySourceIdOrderByStartedAtDesc(source.getId())
                .map(last -> {
                    LocalDateTime next =
                            CronExpression.parse(source.getCollectCron()).next(last.getStartedAt());
                    return next != null && next.isBefore(now);
                })
                .orElse(false);
    }

    private void collect(Long sourceId) {
        try {
            collectService.collect(sourceId, TriggerType.SCHEDULED);
        } catch (RuntimeException e) {
            log.warn("예약 수집 실패 sourceId={}", sourceId, e);
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
