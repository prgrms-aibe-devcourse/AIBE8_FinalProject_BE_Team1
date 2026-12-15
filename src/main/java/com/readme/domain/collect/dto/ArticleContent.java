package com.readme.domain.collect.dto;

import java.time.LocalDateTime;

public record ArticleContent(
        Long id, Long sourceId, String title, String summary, String link, LocalDateTime publishedAt) {}
