package com.readme.domain.news.dto;

import java.time.LocalDateTime;

public record NewsDataNewsItem(
        Long articleId,
        String title,
        String summary,
        String publisherName,
        String publisherDomain,
        LocalDateTime publishedAt) {}
