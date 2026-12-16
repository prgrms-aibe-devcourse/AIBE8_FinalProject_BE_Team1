package com.readme.domain.job.entity;

import com.readme.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Hacker News 채용 글. 사람인 공고(JobPosting)와 달리 경력 · 직군 · 지역이 없어 따로 둔다. (채용공고 정책 POL-JOB-18)
 */
@Entity
@Table(indexes = @Index(name = "idx_hn_job_posting_posted_at", columnList = "posted_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HnJobPosting extends BaseEntity {

    private static final String HN_ITEM_URL_PREFIX = "https://news.ycombinator.com/item?id=";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private Long hnId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 1000)
    private String link;

    @Column(nullable = false, updatable = false)
    private LocalDateTime postedAt;

    public HnJobPosting(Long hnId, String title, String link, LocalDateTime postedAt) {
        this.hnId = hnId;
        this.title = title;
        // 본문만 있고 원문 링크가 없는 채용 글은 HN 글 주소로 연결한다
        this.link = link == null || link.isBlank() ? HN_ITEM_URL_PREFIX + hnId : link;
        this.postedAt = postedAt;
    }
}
