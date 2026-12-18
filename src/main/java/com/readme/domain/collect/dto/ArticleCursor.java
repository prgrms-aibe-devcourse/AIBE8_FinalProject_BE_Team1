package com.readme.domain.collect.dto;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;

public record ArticleCursor(LocalDateTime publishedAt, Long id) {

    private static final ArticleCursor FIRST_PAGE = new ArticleCursor(null, null);

    public static ArticleCursor decode(String value) {
        if (value == null || value.isBlank()) return FIRST_PAGE;
        try {
            String raw = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|");
            if (parts.length != 2) throw new BusinessException(ErrorCode.ARTICLE_INVALID_CURSOR_EXCEPTION);
            return new ArticleCursor(LocalDateTime.parse(parts[0]), Long.parseLong(parts[1]));
        } catch (IllegalArgumentException | DateTimeParseException e) {
            throw new BusinessException(ErrorCode.ARTICLE_INVALID_CURSOR_EXCEPTION);
        }
    }

    public String encode() {
        String raw = publishedAt + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
