package com.readme.domain.collect.dto.request;

import java.time.LocalDateTime;

public record ArticleSaveRequest(
        Long sourceId, String guid, String title, String summary, String link, LocalDateTime publishedAt) {}
