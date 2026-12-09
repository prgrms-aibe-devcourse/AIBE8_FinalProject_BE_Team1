package com.readme.domain.collect.entity;

import com.readme.domain.collect.enums.CollectStatus;
import com.readme.domain.collect.enums.TriggerType;
import com.readme.global.entity.BaseEntity;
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
 * 출처 하나를 한 번 수집한 실행 기록. RSS·Atom 출처와 API 출처 모두 남긴다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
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

    // API 출처만. RSS·Atom 출처는 NULL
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

    // 성공이면 NULL
    @Column(length = 500)
    private String errorMessage;

    public CollectLog(Long sourceId, TriggerType triggerType, LocalDateTime startedAt) {
        this.sourceId = sourceId;
        this.triggerType = triggerType;
        this.startedAt = startedAt;
        this.status = CollectStatus.RUNNING;
    }
}
