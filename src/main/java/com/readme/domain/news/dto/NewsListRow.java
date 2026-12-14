package com.readme.domain.news.dto;

import java.time.LocalDateTime;

public record NewsListRow(
        Long articleId,
        String title,
        String summary,
        String link,
        String publisherName,
        String publisherDomain,
        LocalDateTime publishedAt) {}
