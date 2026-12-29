package grep.teum.domain.news.repository;

import grep.teum.domain.news.entity.ArticleCategory;
import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.enums.Category;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface ArticleCategoryRepository extends JpaRepository<ArticleCategory, Long> {

    boolean existsByArticleAndCategory(NewsArticle article, Category category);

    @Modifying
    @Query("""
            delete from ArticleCategory ac
            where ac.article.articleId in (
            select na.articleId from NewsArticle na where na.publishedAt < :cutoff)
            """)
    int deleteAllPublishedBefore(LocalDateTime cutoff);
}
