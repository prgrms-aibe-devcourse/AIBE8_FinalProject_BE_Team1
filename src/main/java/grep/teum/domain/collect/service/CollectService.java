package grep.teum.domain.collect.service;

import grep.teum.domain.collect.api.ApiCollectContext;
import grep.teum.domain.collect.api.ApiCollector;
import grep.teum.domain.collect.api.ApiCollectorRegistry;
import grep.teum.domain.collect.api.QuotaGuard;
import grep.teum.domain.collect.dto.CollectCompletedEvent;
import grep.teum.domain.collect.dto.CollectResult;
import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.SourceFormat;
import grep.teum.domain.collect.enums.TriggerType;
import grep.teum.domain.collect.repository.CollectLogRepository;
import grep.teum.domain.collect.repository.SourceRepository;
import grep.teum.domain.collect.rss.RssCollector;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class CollectService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SourceRepository sourceRepository;
    private final CollectLogRepository collectLogRepository;
    private final RssCollector rssCollector;
    private final ApiCollectorRegistry apiCollectorRegistry;
    private final QuotaGuard quotaGuard;
    private final ApplicationEventPublisher eventPublisher;
    private final Set<Long> runningSourceIds = ConcurrentHashMap.newKeySet();

    public CollectLog collect(Long sourceId, TriggerType triggerType) {
        Source source = sourceRepository
                .findById(sourceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION));
        if (!source.isEnabled()) throw new BusinessException(ErrorCode.SOURCE_DISABLED_EXCEPTION);
        if (!runningSourceIds.add(sourceId)) {
            CollectLog lockedLog = CollectLog.locked(
                    sourceId, triggerType, ErrorCode.COLLECT_LOCKED_EXCEPTION.getMessage(), LocalDateTime.now(SEOUL));
            return collectLogRepository.save(lockedLog);
        }

        try {
            return run(source, triggerType);
        } finally {
            runningSourceIds.remove(sourceId);
        }
    }

    private CollectLog run(Source source, TriggerType triggerType) {
        Long sourceId = source.getId();
        CollectLog collectLog =
                collectLogRepository.save(new CollectLog(sourceId, triggerType, LocalDateTime.now(SEOUL)));
        List<Long> newArticleIds = new ArrayList<>();
        try {
            CollectResult result = switch (source.getFormat()) {
                case RSS_2_0, ATOM -> rssCollector.collect(source, newArticleIds);
                case API -> collectApi(source, collectLog);
            };
            collectLog.succeed(result, LocalDateTime.now(SEOUL));
        } catch (BusinessException e) {
            log.warn("수집 실패 sourceId={}", sourceId, e);
            collectLog.fail(e.getErrorCode().getMessage(), LocalDateTime.now(SEOUL));
        } catch (RuntimeException e) {
            log.warn("수집 실패 sourceId={}", sourceId, e);
            collectLog.fail(e.getClass().getSimpleName(), LocalDateTime.now(SEOUL));
        }
        CollectLog finished = collectLogRepository.save(collectLog);
        if (source.getFormat() != SourceFormat.API) {
            eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.copyOf(newArticleIds)));
        }
        return finished;
    }

    private CollectResult collectApi(Source source, CollectLog collectLog) {
        LocalDate startDate = LocalDate.now(SEOUL);
        int before = quotaGuard.todayCount(source.getId());
        try {
            ApiCollectContext context =
                    new ApiCollectContext(source.getId(), collectLog.getId(), source.getUrl(), source.getDailyLimit());
            ApiCollector collector = apiCollectorRegistry.get(source.getCollectorKey());
            return collector.collect(context);
        } finally {
            int after = quotaGuard.todayCount(source.getId());
            boolean sameDay = startDate.equals(LocalDate.now(SEOUL));
            if (sameDay) collectLog.recordCallCount(after - before);
        }
    }
}
