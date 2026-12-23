package grep.teum.domain.collect.service;

import grep.teum.domain.collect.dto.response.CollectStatusResponse;
import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.CollectStatus;
import grep.teum.domain.collect.mapper.CollectLogMapper;
import grep.teum.domain.collect.repository.CollectLogRepository;
import grep.teum.domain.collect.repository.SourceRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollectLogService {

    private final SourceRepository sourceRepository;
    private final CollectLogRepository collectLogRepository;
    private final CollectLogMapper collectLogMapper;

    public Optional<LocalDateTime> findLastSuccessStartedAt(String collectorKey) {
        Optional<Source> source = sourceRepository.findByCollectorKey(collectorKey);
        return source.flatMap(value -> findLastSuccessStartedAt(value.getId()));
    }

    public List<CollectStatusResponse> getCollectStatuses() {
        List<Source> sources = sourceRepository.findAll(Sort.by("id"));
        return sources.stream().map(this::toStatusResponse).toList();
    }

    private CollectStatusResponse toStatusResponse(Source source) {
        CollectLog lastLog = collectLogRepository
                .findFirstBySourceIdAndStatusNotOrderByStartedAtDesc(source.getId(), CollectStatus.LOCKED)
                .orElse(null);
        LocalDateTime lastSuccessStartedAt =
                findLastSuccessStartedAt(source.getId()).orElse(null);
        return collectLogMapper.toStatusResponse(source, lastLog, lastSuccessStartedAt);
    }

    private Optional<LocalDateTime> findLastSuccessStartedAt(Long sourceId) {
        return collectLogRepository
                .findFirstBySourceIdAndStatusOrderByStartedAtDesc(sourceId, CollectStatus.SUCCESS)
                .map(CollectLog::getStartedAt);
    }
}
