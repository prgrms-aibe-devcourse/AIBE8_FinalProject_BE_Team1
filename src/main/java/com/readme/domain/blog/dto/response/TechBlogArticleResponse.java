package com.readme.domain.blog.dto.response;

import java.time.LocalDateTime;

public record TechBlogArticleResponse(
        Long id, String title, String content, String link, String source, LocalDateTime date) {}
