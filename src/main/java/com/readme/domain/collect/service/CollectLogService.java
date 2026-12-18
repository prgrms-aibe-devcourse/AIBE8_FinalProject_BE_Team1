package com.readme.domain.collect.service;

import com.readme.domain.collect.entity.CollectLog;
import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.CollectStatus;
import com.readme.domain.collect.repository.CollectLogRepository;
import com.readme.domain.collect.repository.SourceRepository;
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
