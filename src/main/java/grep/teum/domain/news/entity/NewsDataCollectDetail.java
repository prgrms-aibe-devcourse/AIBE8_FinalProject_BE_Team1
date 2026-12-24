package grep.teum.domain.news.entity;

import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsDataStopReason;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "newsdata_collect_detail",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_newsdata_collect_detail_log_category",
                        columnNames = {"collect_log_id", "category"}))
public class NewsDataCollectDetail extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "collect_log_id", nullable = false)
    private Long collectLogId;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private Category category;

    @Column(name = "fetched_count", nullable = false)
    private int fetchedCount;

    @Column(name = "saved_count", nullable = false)
    private int savedCount;

    @Column(name = "duplicate_count", nullable = false)
    private int duplicateCount;

    @Column(name = "skipped_count", nullable = false)
    private int skippedCount;

    @Column(name = "used_credits", nullable = false)
    private int usedCredits;

    @Enumerated(EnumType.STRING)
    @Column(name = "stop_reason", columnDefinition = "varchar(50)", nullable = false)
    private NewsDataStopReason stopReason;

    public NewsDataCollectDetail(
            Long collectLogId,
            Category category,
            int fetchedCount,
            int savedCount,
            int duplicateCount,
            int skippedCount,
            int usedCredits,
            NewsDataStopReason stopReason) {
        this.collectLogId = collectLogId;
        this.category = category;
        this.fetchedCount = fetchedCount;
        this.savedCount = savedCount;
        this.duplicateCount = duplicateCount;
        this.skippedCount = skippedCount;
        this.usedCredits = usedCredits;
        this.stopReason = stopReason;
    }
}
