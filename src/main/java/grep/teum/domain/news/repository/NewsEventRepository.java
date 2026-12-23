package grep.teum.domain.news.repository;

import grep.teum.domain.news.entity.NewsEvent;
import grep.teum.domain.news.enums.Block;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface NewsEventRepository extends JpaRepository<NewsEvent, Long> {

    List<NewsEvent> findAllByBlockAndCreatedAtAfter(Block block, LocalDateTime createdAt);

    @Query("""
            select e from NewsEvent e
            where exists (select 1 from NewsArticle na where na.event = e)
            and not exists (select 1 from NewsArticle na where na.event = e and na.isRepresentative = true)
            """)
    List<NewsEvent> findAllWithoutRepresentative();

    @Modifying
    @Query("delete from NewsEvent e where not exists (select 1 from NewsArticle na where na.event = e)")
    int deleteAllEmpty();
}
