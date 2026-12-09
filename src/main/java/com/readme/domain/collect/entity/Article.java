package com.readme.domain.collect.entity;

import com.readme.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * RSS·Atom으로 수집한 글. 기술 블로그·뉴스(RSS)·GeekNews 글이 모두 여기에 저장된다.
 * created_at이 수집 시각이다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_article_source_guid",
                        columnNames = {"source_id", "guid"}))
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

    @Column(length = 1000, nullable = false)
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
