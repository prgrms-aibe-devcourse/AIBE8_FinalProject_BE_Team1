package com.readme.domain.collect.service;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.api.ApiCollectorRegistry;
import com.readme.domain.collect.api.QuotaGuard;
import com.readme.domain.collect.dto.CollectCompletedEvent;
import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.collect.entity.CollectLog;
import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.SourceFormat;
import com.readme.domain.collect.enums.TriggerType;
import com.readme.domain.collect.repository.CollectLogRepository;
import com.readme.domain.collect.repository.SourceRepository;
import com.readme.domain.collect.rss.RssCollector;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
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
        if (!runningSourceIds.add(sourceId))
            return collectLogRepository.save(CollectLog.locked(
                    sourceId, triggerType, ErrorCode.COLLECT_LOCKED_EXCEPTION.getMessage(), LocalDateTime.now(SEOUL)));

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
        if (source.getFormat() != SourceFormat.API)
            eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.copyOf(newArticleIds)));
        return finished;
    }

    private CollectResult collectApi(Source source, CollectLog collectLog) {
        LocalDate startDate = LocalDate.now(SEOUL);
        int before = quotaGuard.todayCount(source.getId());
        try {
            ApiCollectContext context =
                    new ApiCollectContext(source.getId(), collectLog.getId(), source.getUrl(), source.getDailyLimit());
            return apiCollectorRegistry.get(source.getCollectorKey()).collect(context);
        } finally {
            int after = quotaGuard.todayCount(source.getId());
            if (startDate.equals(LocalDate.now(SEOUL))) collectLog.recordCallCount(after - before);
        }
    }
}
