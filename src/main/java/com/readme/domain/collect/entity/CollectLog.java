package com.readme.domain.collect.entity;

import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.collect.enums.CollectStatus;
import com.readme.domain.collect.enums.TriggerType;
import com.readme.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(indexes = @Index(name = "idx_collect_log_last_success", columnList = "source_id, status, started_at"))
public class CollectLog extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long sourceId;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private CollectStatus status;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private TriggerType triggerType;

    // API 출처만 사용. RSS·Atom 출처와 자정을 넘긴 API 실행은 NULL
    private Integer callCount;

    @Column(nullable = false)
    private LocalDateTime startedAt;

    // 진행 중이면 NULL
    private LocalDateTime finishedAt;

    @Column(nullable = false)
    private int savedCount;

    @Column(nullable = false)
    private int duplicateCount;

    @Column(nullable = false)
    private int skippedCount;

    // 성공이면 NULL. ErrorCode 문장이나 예외 이름만 담는다
    private String errorMessage;

    public CollectLog(Long sourceId, TriggerType triggerType, LocalDateTime startedAt) {
        this.sourceId = sourceId;
        this.triggerType = triggerType;
        this.startedAt = startedAt;
        this.status = CollectStatus.RUNNING;
    }

    public static CollectLog locked(Long sourceId, TriggerType triggerType, String reason, LocalDateTime at) {
        CollectLog collectLog = new CollectLog(sourceId, triggerType, at);
        collectLog.status = CollectStatus.LOCKED;
        collectLog.errorMessage = reason;
        collectLog.finishedAt = at;
        return collectLog;
    }

    public void recordCallCount(int callCount) {
        this.callCount = callCount;
    }

    public void succeed(CollectResult result, LocalDateTime finishedAt) {
        this.status = CollectStatus.SUCCESS;
        this.savedCount = result.savedCount();
        this.duplicateCount = result.duplicateCount();
        this.skippedCount = result.skippedCount();
        this.finishedAt = finishedAt;
    }

    // reason은 실패 종류만 담는다. 자세한 원인은 서버 로그에 남긴다
    public void fail(String reason, LocalDateTime finishedAt) {
        this.status = CollectStatus.FAILED;
        this.errorMessage = reason;
        this.finishedAt = finishedAt;
    }
}
