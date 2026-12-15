package com.readme.domain.collect.entity;

import com.readme.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_article_source_guid",
                        columnNames = {"source_id", "guid"}),
        indexes = @Index(name = "idx_article_link", columnList = "link"))
public class Article extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    // RSS guid, Atom id, 둘 다 없으면 원문 링크
    @Column(length = 500, nullable = false)
    private String guid;

    @Column(length = 500, nullable = false)
    private String title;

    @Column(length = 1000, nullable = false)
    private String summary;

    @Column(length = 500, nullable = false)
    private String link;

    // 피드에 발행 시각이 없으면 수집 시각
    @Column(nullable = false)
    private LocalDateTime publishedAt;

    public Article(Long sourceId, String guid, String title, String summary, String link, LocalDateTime publishedAt) {
        this.sourceId = sourceId;
        this.guid = guid;
        this.title = title;
        this.summary = summary;
        this.link = link;
        this.publishedAt = publishedAt;
    }
}
