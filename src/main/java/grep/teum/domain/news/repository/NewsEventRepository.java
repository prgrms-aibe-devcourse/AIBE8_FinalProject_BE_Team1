package grep.teum.domain.news.repository;

import grep.teum.domain.news.entity.NewsEvent;
import grep.teum.domain.news.enums.Block;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NewsEventRepository extends JpaRepository<NewsEvent, Long> {

    List<NewsEvent> findAllByBlockAndCreatedAtAfter(Block block, LocalDateTime createdAt);
}
