package grep.teum.domain.news.repository;

import grep.teum.domain.news.dto.NewsListRow;
import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.entity.NewsEvent;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface NewsArticleRepository extends JpaRepository<NewsArticle, Long> {

    @Query("""
            SELECT new grep.teum.domain.news.dto.NewsListRow(
                na.articleId, a.title, a.summary, a.link, na.publisherName, na.publisherDomain, na.publishedAt)
            FROM NewsArticle na
            JOIN Article a ON a.id = na.articleId
            WHERE na.block = :block AND na.isRepresentative = true
            AND EXISTS (
                SELECT 1 FROM ArticleCategory ac
                WHERE ac.article = na AND ac.category = :category)
            AND (na.publishedAt < :publishedAt OR (na.publishedAt = :publishedAt AND na.articleId < :articleId))
            ORDER BY na.publishedAt DESC, na.articleId DESC
            """)
    List<NewsListRow> findNewsBlock(
            Block block, Category category, LocalDateTime publishedAt, Long articleId, Limit limit);

    @Query("""
            SELECT new grep.teum.domain.news.dto.NewsListRow(
                na.articleId, a.title, a.summary, a.link, na.publisherName, na.publisherDomain, na.publishedAt)
            FROM NewsArticle na
            JOIN Article a on a.id = na.articleId
            WHERE na.block = :block AND na.isRepresentative = true
            AND EXISTS (
                SELECT 1 FROM ArticleCategory ac
                WHERE ac.article = na AND ac.category = :category)
            AND na.publishedAt >= :baseline
            AND ((CASE WHEN na.publisherDomain = :koreanDomain THEN 0 ELSE 1 END) > :section
                OR ((CASE WHEN na.publisherDomain = :koreanDomain THEN 0 ELSE 1 END) = :section
                    AND na.publishedAt < :publishedAt)
                OR ((CASE WHEN na.publisherDomain = :koreanDomain THEN 0 ELSE 1 END) = :section
                    AND na.publishedAt = :publishedAt
                    AND na.articleId < :articleId))
            ORDER BY (CASE WHEN na.publisherDomain = :koreanDomain THEN 0 ELSE 1 END),
                    na.publishedAt DESC, na.articleId DESC
            """)
    List<NewsListRow> findRealtimeBlock(
            Block block,
            Category category,
            LocalDateTime baseline,
            String koreanDomain,
            int section,
            LocalDateTime publishedAt,
            Long articleId,
            Limit limit);

    @Query("""
            SELECT new grep.teum.domain.news.dto.NewsListRow(
                na.articleId, a.title, a.summary, a.link, na.publisherName, na.publisherDomain, na.publishedAt)
            FROM NewsArticle na
            JOIN Article a ON a.id = na.articleId
            WHERE na.isRepresentative = true
            AND EXISTS (
                SELECT 1 FROM NewsTag nt
                WHERE nt.article = na AND nt.keywordId IN :keywordIds)
            AND (na.publishedAt < :publishedAt OR (na.publishedAt = :publishedAt AND na.articleId < :articleId))
            ORDER BY na.publishedAt DESC, na.articleId DESC
            """)
    List<NewsListRow> findSubscribed(List<Long> keywordIds, LocalDateTime publishedAt, Long articleId, Limit limit);

    @Modifying
    @Query("delete from NewsArticle na where na.publishedAt < :cutoff")
    int deleteAllPublishedBefore(LocalDateTime cutoff);

    @Query("""
            SELECT COUNT(na)
            FROM NewsArticle na
            WHERE na.isRepresentative = true
            AND EXISTS (
                SELECT 1 FROM NewsTag nt
                WHERE nt.article = na AND nt.keywordId = :keywordId)
            """)
    long countSubscribed(Long keywordId);

    @Query("select na from NewsArticle na where na.event = :event and na.isRepresentative = true")
    Optional<NewsArticle> findRepresentative(NewsEvent event);

    List<NewsArticle> findAllByEvent(NewsEvent event);

    List<NewsArticle> findAllByPublishedAtGreaterThanEqual(LocalDateTime publishedFrom);
}
