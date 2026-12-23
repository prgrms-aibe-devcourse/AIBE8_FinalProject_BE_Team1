package grep.teum.domain.techfeed.repository;

import grep.teum.domain.techfeed.entity.GeekNewsTag;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface GeekNewsTagRepository extends JpaRepository<GeekNewsTag, Long> {

    // (keyword_id, article_id)가 유니크라 태그 수가 곧 그 키워드가 붙은 글 수다
    long countByKeywordId(Long keywordId);

    // 글은 collect 도메인 테이블이라 join하지 않는다. 태그에 둔 발행 시각으로 커서를 건다
    @Query("""
            select t from GeekNewsTag t
            where t.keywordId = :keywordId
              and (t.publishedAt < :publishedAt or (t.publishedAt = :publishedAt and t.articleId < :articleId))
            order by t.publishedAt desc, t.articleId desc
            """)
    List<GeekNewsTag> findKeywordTags(Long keywordId, LocalDateTime publishedAt, Long articleId, Limit limit);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from GeekNewsTag t where t.publishedAt < :cutoff")
    int deleteAllPublishedBefore(LocalDateTime cutoff);
}
