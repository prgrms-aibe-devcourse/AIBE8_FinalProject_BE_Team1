package grep.teum.domain.techfeed.repository;

import grep.teum.domain.techfeed.entity.GeekNewsTag;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface GeekNewsTagRepository extends JpaRepository<GeekNewsTag, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from GeekNewsTag t where t.publishedAt < :cutoff")
    int deleteAllPublishedBefore(LocalDateTime cutoff);
}
