package grep.teum.domain.collect.scheduler;

import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.CollectStatus;
import grep.teum.domain.collect.enums.TriggerType;
import grep.teum.domain.collect.repository.CollectLogRepository;
import grep.teum.domain.collect.repository.SourceRepository;
import grep.teum.domain.collect.service.CollectService;
import grep.teum.global.exception.ErrorCode;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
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
@ConditionalOnProperty(name = "teum.collect.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class CollectScheduler {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int THREAD_COUNT = 4;

    private final SourceRepository sourceRepository;
    private final CollectLogRepository collectLogRepository;
    private final CollectService collectService;
    private final ExecutorService executor = Executors.newFixedThreadPool(
            THREAD_COUNT, Thread.ofPlatform().name("collect-", 0).factory());

    // ApplicationReadyEvent보다 먼저 예약 수집이 시작될 수 있어 여기서 정리한다
    // shortcut: 서버 한 대일 때만 맞다. 서버를 늘리면 다른 서버가 수집 중인 기록을 구분해야 한다
    @PostConstruct
    void failInterruptedCollects() {
        List<CollectLog> interruptedLogs = collectLogRepository.findAllByStatus(CollectStatus.RUNNING);
        LocalDateTime now = LocalDateTime.now(SEOUL);

        for (CollectLog interruptedLog : interruptedLogs) {
            interruptedLog.fail(ErrorCode.COLLECT_INTERRUPTED_EXCEPTION.getMessage(), now);
        }
        collectLogRepository.saveAll(interruptedLogs);
    }

    @Scheduled(cron = "0 * * * * *")
    public void collectDueSources() {
        collectDueSources(LocalDateTime.now(SEOUL).truncatedTo(ChronoUnit.MINUTES));
    }

    void collectDueSources(LocalDateTime minute) {
        List<Source> enabledSources = sourceRepository.findAllByEnabledTrue();

        for (Source source : enabledSources) {
            if (isDue(source, minute)) {
                submitCollect(source.getId());
            }
        }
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
        List<Source> enabledSources = sourceRepository.findAllByEnabledTrue();

        for (Source source : enabledSources) {
            if (isMissed(source, now)) {
                submitCollect(source.getId());
            }
        }
    }

    private boolean isMissed(Source source, LocalDateTime now) {
        Optional<CollectLog> lastLog = collectLogRepository.findFirstBySourceIdOrderByStartedAtDesc(source.getId());
        if (lastLog.isEmpty()) return false;

        LocalDateTime lastStartedAt = lastLog.get().getStartedAt();
        LocalDateTime next = CronExpression.parse(source.getCollectCron()).next(lastStartedAt);
        return next != null && next.isBefore(now);
    }

    private void submitCollect(Long sourceId) {
        executor.execute(() -> collect(sourceId));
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
