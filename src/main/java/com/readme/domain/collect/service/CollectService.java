package com.readme.domain.collect.service;

import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.collect.entity.CollectLog;
import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.TriggerType;
import com.readme.domain.collect.repository.CollectLogRepository;
import com.readme.domain.collect.repository.SourceRepository;
import com.readme.domain.collect.rss.RssCollector;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class CollectService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SourceRepository sourceRepository;
    private final CollectLogRepository collectLogRepository;
    private final RssCollector rssCollector;

    public CollectLog collect(Long sourceId, TriggerType triggerType) {
        Source source = sourceRepository
                .findById(sourceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION));
        if (!source.isEnabled()) throw new BusinessException(ErrorCode.SOURCE_DISABLED_EXCEPTION);

        Function<Source, CollectResult> collector = switch (source.getFormat()) {
            case RSS_2_0, ATOM -> rssCollector::collect;
            case API -> throw new UnsupportedOperationException("API 수집은 #68에서 붙인다");
        };

        CollectLog collectLog =
                collectLogRepository.save(new CollectLog(sourceId, triggerType, LocalDateTime.now(SEOUL)));
        try {
            collectLog.succeed(collector.apply(source), LocalDateTime.now(SEOUL));
        } catch (BusinessException e) {
            log.warn("수집 실패 sourceId={}", sourceId, e);
            collectLog.fail(e.getErrorCode().getMessage(), LocalDateTime.now(SEOUL));
        } catch (RuntimeException e) {
            log.warn("수집 실패 sourceId={}", sourceId, e);
            collectLog.fail(e.getClass().getSimpleName(), LocalDateTime.now(SEOUL));
        }
        return collectLogRepository.save(collectLog);
    }
}
