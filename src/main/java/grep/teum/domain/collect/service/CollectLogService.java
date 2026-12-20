package grep.teum.domain.collect.service;

import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.CollectStatus;
import grep.teum.domain.collect.repository.CollectLogRepository;
import grep.teum.domain.collect.repository.SourceRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollectLogService {

    private final SourceRepository sourceRepository;
    private final CollectLogRepository collectLogRepository;

    public Optional<LocalDateTime> findLastSuccessStartedAt(String collectorKey) {
        Optional<Source> source = sourceRepository.findByCollectorKey(collectorKey);
        return source.flatMap(value -> collectLogRepository
                .findFirstBySourceIdAndStatusOrderByStartedAtDesc(value.getId(), CollectStatus.SUCCESS)
                .map(CollectLog::getStartedAt));
    }
}
