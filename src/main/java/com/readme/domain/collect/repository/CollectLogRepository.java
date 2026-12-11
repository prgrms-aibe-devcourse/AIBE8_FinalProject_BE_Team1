package com.readme.domain.collect.repository;

import com.readme.domain.collect.entity.CollectLog;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CollectLogRepository extends JpaRepository<CollectLog, Long> {

    Optional<CollectLog> findFirstBySourceIdOrderByStartedAtDesc(Long sourceId);
}
