package com.readme.domain.collect.repository;

import com.readme.domain.collect.entity.CollectLog;
import com.readme.domain.collect.enums.CollectStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CollectLogRepository extends JpaRepository<CollectLog, Long> {

    // 출처 ID로 로그를 조회해서 시작 시간이 가장 최근인 한 건을 조회
    Optional<CollectLog> findFirstBySourceIdOrderByStartedAtDesc(Long sourceId);

    // 출처 ID(sourceId)와 수집 상태(status)로 수집 로그(CollectLog)를 조회
    Optional<CollectLog> findFirstBySourceIdAndStatusOrderByStartedAtDesc(Long sourceId, CollectStatus status);
}
