package com.readme.domain.news.entity;

import com.readme.domain.news.enums.Block;
import com.readme.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NewsArticle extends BaseEntity {

    @Id
    private Long articleId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private NewsEvent event;

    @Column(nullable = false, length = 100)
    private String publisherName;

    @Column(nullable = false, length = 255)
    private String publisherDomain;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private Block block;

    @Column(name = "is_representative", nullable = false)
    private boolean isRepresentative;

    @Column(nullable = false, updatable = false)
    private LocalDateTime publishedAt;

    public NewsArticle(
            Long articleId, String publisherName, String publisherDomain, Block block, LocalDateTime publishedAt) {
        this.articleId = articleId;
        this.publisherName = publisherName;
        this.publisherDomain = publisherDomain;
        this.block = block;
        this.isRepresentative = true;
        this.publishedAt = publishedAt;
    }
}
