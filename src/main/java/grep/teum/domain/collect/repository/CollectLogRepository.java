package grep.teum.domain.collect.repository;

import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.enums.CollectStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CollectLogRepository extends JpaRepository<CollectLog, Long> {

    Optional<CollectLog> findFirstBySourceIdOrderByStartedAtDesc(Long sourceId);

    Optional<CollectLog> findFirstBySourceIdAndStatusOrderByStartedAtDesc(Long sourceId, CollectStatus status);

    Optional<CollectLog> findFirstBySourceIdAndStatusNotOrderByStartedAtDesc(Long sourceId, CollectStatus status);

    List<CollectLog> findAllByStatus(CollectStatus status);

    List<CollectLog> findAllBySourceIdOrderByStartedAtDescIdDesc(Long sourceId, Limit limit);
}
