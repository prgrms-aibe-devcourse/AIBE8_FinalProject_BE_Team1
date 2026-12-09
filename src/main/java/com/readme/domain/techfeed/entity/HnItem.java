package com.readme.domain.techfeed.entity;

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
 * Hacker News 글. 인기글 블록과 최신글 블록이 이 테이블 하나를 같이 쓴다.
 */
@Entity
@Table(
        indexes = {
            @Index(name = "idx_hn_item_top_rank", columnList = "top_rank"),
            @Index(name = "idx_hn_item_posted_at", columnList = "posted_at")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HnItem extends BaseEntity {

    private static final String DISCUSSION_URL_PREFIX = "https://news.ycombinator.com/item?id=";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long hnId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 1000)
    private String link;

    @Column(nullable = false, length = 100)
    private String discussionLink;

    @Column(nullable = false, updatable = false)
    private LocalDateTime postedAt;

    // 이번 수집의 인기글 순위 (1위부터). 인기글이 아니면 NULL
    private Integer topRank;

    public HnItem(Long hnId, String title, String link, LocalDateTime postedAt, Integer topRank) {
        this.hnId = hnId;
        this.title = title;
        this.discussionLink = DISCUSSION_URL_PREFIX + hnId;
        // Ask HN처럼 원문이 없는 글은 HN이 url을 주지 않아서 토론 페이지로 연결한다
        this.link = link == null || link.isBlank() ? discussionLink : link;
        this.postedAt = postedAt;
        this.topRank = topRank;
    }

    public void updateTopRank(int topRank) {
        this.topRank = topRank;
    }
}
