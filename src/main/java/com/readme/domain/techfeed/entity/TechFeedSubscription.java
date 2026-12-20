package com.readme.domain.techfeed.entity;

import com.readme.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 테크 피드 키워드 구독. 뉴스 구독과 따로 센다 (테크 피드 정책 POL-FEED-19 · 23). 키워드는 keyword 도메인 데이터라 id만 둔다.
 */
@Entity
@Table(
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_tech_feed_subscription_member_keyword",
                        columnNames = {"member_id", "keyword_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TechFeedSubscription extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "keyword_id", nullable = false)
    private Long keywordId;

    public TechFeedSubscription(Long memberId, Long keywordId) {
        this.memberId = memberId;
        this.keywordId = keywordId;
    }
}
