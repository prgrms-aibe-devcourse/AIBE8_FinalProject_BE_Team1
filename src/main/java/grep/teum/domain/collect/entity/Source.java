package grep.teum.domain.collect.entity;

import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.enums.SourceFormat;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 글을 가져올 출처(RSS·Atom 피드 또는 API). 수집 상태는 collect_log에서 읽는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        uniqueConstraints = {
            @UniqueConstraint(name = "uk_source_url", columnNames = "url"),
            @UniqueConstraint(name = "uk_source_name", columnNames = "name"),
            @UniqueConstraint(name = "uk_source_slug", columnNames = "slug"),
            @UniqueConstraint(name = "uk_source_collector_key", columnNames = "collector_key")
        })
public class Source extends BaseEntity {

    public static final int DEFAULT_SUMMARY_MAX_LENGTH = 150;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 100, nullable = false)
    private String name;

    // 기술 블로그 출처만 사용. 회사 파일 이름이 된다
    @Column(length = 50)
    private String slug;

    @Column(length = 500, nullable = false)
    private String url;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private SourceFormat format;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private SourceDomain domain;

    // Spring cron 6자리 (초 분 시 일 월 요일)
    @Column(length = 50, nullable = false)
    private String collectCron;

    // API 출처만 사용. NULL이면 제한 없음
    private Integer dailyLimit;

    // API 출처만 사용. ApiCollector.collectorKey()와 같은 값
    @Column(length = 30)
    private String collectorKey;

    // RSS·Atom 출처만 사용. NULL이면 요약을 줄이지 않는다 (요약 칸 길이 1000자에서만 자름)
    private Integer summaryMaxLength;

    @Column(nullable = false)
    private boolean enabled;

    public Source(
            String name,
            String slug,
            String url,
            SourceFormat format,
            SourceDomain domain,
            String collectCron,
            Integer dailyLimit,
            String collectorKey,
            Integer summaryMaxLength) {
        this.name = name;
        this.slug = slug;
        this.url = url;
        this.format = format;
        this.domain = domain;
        this.collectCron = collectCron;
        this.dailyLimit = dailyLimit;
        this.collectorKey = collectorKey;
        this.summaryMaxLength = summaryMaxLength;
        this.enabled = true;
    }

    public void changeEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
