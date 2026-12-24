package grep.teum.domain.collect.repository;

import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.enums.CollectStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CollectLogRepository extends JpaRepository<CollectLog, Long> {

    // 출처 ID로 로그를 조회해서 시작 시간이 가장 최근인 한 건을 조회
    Optional<CollectLog> findFirstBySourceIdOrderByStartedAtDesc(Long sourceId);

    // 출처 ID(sourceId)와 수집 상태(status)로 수집 로그(CollectLog)를 조회
    Optional<CollectLog> findFirstBySourceIdAndStatusOrderByStartedAtDesc(Long sourceId, CollectStatus status);

    // 출처 ID로 조회하되 넘긴 상태(status)의 로그는 빼고 시작 시간이 가장 최근인 한 건을 조회
    Optional<CollectLog> findFirstBySourceIdAndStatusNotOrderByStartedAtDesc(Long sourceId, CollectStatus status);

    List<CollectLog> findAllBySourceIdOrderByStartedAtDescIdDesc(Long sourceId, Limit limit);
}
