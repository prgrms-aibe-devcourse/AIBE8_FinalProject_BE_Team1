package grep.teum.domain.collect.repository;

import grep.teum.domain.collect.entity.Article;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ArticleRepository extends JpaRepository<Article, Long> {

    @Query("select a.guid from Article a where a.sourceId = :sourceId and a.guid in :guids")
    Set<String> findSavedGuids(Long sourceId, List<String> guids);

    boolean existsBySourceIdAndGuid(Long sourceId, String guid);

    Optional<Article> findBySourceIdAndGuid(Long sourceId, String guid);

    boolean existsByLink(String link);

    @Query("""
            select a from Article a
            where a.sourceId = :sourceId
            and (:baseline is null or a.publishedAt >= :baseline)
            and (:publishedAt is null
                or a.publishedAt < :publishedAt
                or (a.publishedAt = :publishedAt and a.id < :id))
            order by a.publishedAt desc, a.id desc
            """)
    List<Article> findLatest(Long sourceId, LocalDateTime baseline, LocalDateTime publishedAt, Long id, Limit limit);

    @Modifying
    @Query("delete from Article a where a.id in :articleIds")
    int deleteAllByIds(List<Long> articleIds);

    @Modifying
    @Query("delete from Article a where a.sourceId = :sourceId")
    int deleteAllBySourceId(Long sourceId);

    @Modifying
    @Query("delete from Article a where a.sourceId = :sourceId and a.publishedAt < :publishedBefore")
    int deleteAllBySourceIdPublishedBefore(Long sourceId, LocalDateTime publishedBefore);
}
