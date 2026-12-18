package com.readme.domain.news.dto;

import java.time.LocalDateTime;

public record RssNewsItem(Long articleId, String title, String summary, LocalDateTime publishedAt) {}
