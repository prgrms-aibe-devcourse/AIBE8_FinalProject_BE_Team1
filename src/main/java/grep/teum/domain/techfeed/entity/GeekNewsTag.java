package grep.teum.domain.techfeed.entity;

import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * GeekNews 글에 걸린 키워드. 글은 collect 도메인의 article이라 id만 둔다.
 * 7일 정리 때 article을 읽지 않고 지울 수 있게 글의 발행 시각을 함께 둔다.
 */
@Entity
@Table(
        name = "geeknews_tag",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_geeknews_tag_keyword_article",
                        columnNames = {"keyword_id", "article_id"}),
        indexes = @Index(name = "idx_geeknews_tag_published_at", columnList = "published_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GeekNewsTag extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "article_id", nullable = false)
    private Long articleId;

    @Column(name = "keyword_id", nullable = false)
    private Long keywordId;

    @Column(name = "published_at", nullable = false)
    private LocalDateTime publishedAt;

    public GeekNewsTag(Long articleId, Long keywordId, LocalDateTime publishedAt) {
        this.articleId = articleId;
        this.keywordId = keywordId;
        this.publishedAt = publishedAt;
    }
}
