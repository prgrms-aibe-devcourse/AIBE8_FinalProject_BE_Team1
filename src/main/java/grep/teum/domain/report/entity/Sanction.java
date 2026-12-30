package grep.teum.domain.report.entity;

import grep.teum.domain.report.enums.SanctionType;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 신고가 승인되어 받은 경고나 글쓰기 정지. 한 번에 한 줄씩 쌓는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Sanction extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false)
    private Long reportId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private SanctionType type;

    // 경고는 글쓰기를 막지 않아서 null이다
    private LocalDateTime endsAt;

    public Sanction(Long memberId, Long reportId, SanctionType type, LocalDateTime now) {
        this.memberId = memberId;
        this.reportId = reportId;
        this.type = type;
        this.endsAt = type == SanctionType.WARNING ? null : now.plusDays(type.getSuspensionDays());
    }

    public boolean isSuspendedAt(LocalDateTime now) {
        return endsAt != null && endsAt.isAfter(now);
    }
}
