package com.readme.domain.news.dto.response;

import java.time.LocalDateTime;

public record NewsResponse(Long id, String title, String content, String link, String source, LocalDateTime date) {}
