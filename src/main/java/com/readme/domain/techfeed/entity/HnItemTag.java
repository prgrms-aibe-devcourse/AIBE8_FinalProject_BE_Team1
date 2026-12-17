package com.readme.domain.techfeed.entity;

import com.readme.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Hacker News 글에 걸린 키워드. 테크 피드 구독 모아 보기에서 쓴다. 키워드는 keyword 도메인 데이터라 id만 둔다.
 */
@Entity
@Table(
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_hn_item_tag_keyword_hn_item",
                        columnNames = {"keyword_id", "hn_item_id"}),
        indexes = @Index(name = "idx_hn_item_tag_hn_item", columnList = "hn_item_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HnItemTag extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hn_item_id", nullable = false, foreignKey = @ForeignKey(name = "fk_hn_item_tag_hn_item"))
    private HnItem hnItem;

    @Column(name = "keyword_id", nullable = false)
    private Long keywordId;

    public HnItemTag(HnItem hnItem, Long keywordId) {
        this.hnItem = hnItem;
        this.keywordId = keywordId;
    }
}
