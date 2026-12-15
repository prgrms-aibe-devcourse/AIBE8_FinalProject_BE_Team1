package com.readme.domain.news.dto;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;

public record NewsCursor(int section, LocalDateTime publishedAt, Long articleId) {

    private static final int FIRST_SECTION = 0;
    private static final LocalDateTime LATEST_POSSIBLE = LocalDateTime.of(9999, 12, 31, 23, 59, 59);

    public static NewsCursor first() {
        return new NewsCursor(FIRST_SECTION, LATEST_POSSIBLE, Long.MAX_VALUE);
    }

    public static NewsCursor decode(String value) {
        if (value == null || value.isBlank()) {
            return first();
        }
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(value);
            String raw = new String(bytes, StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|");

            if (parts.length != 3) {
                throw new BusinessException(ErrorCode.NEWS_INVALID_CURSOR_EXCEPTION);
            }
            return new NewsCursor(Integer.parseInt(parts[0]), LocalDateTime.parse(parts[1]), Long.parseLong(parts[2]));

        } catch (IllegalArgumentException | DateTimeParseException e) {
            throw new BusinessException(ErrorCode.NEWS_INVALID_CURSOR_EXCEPTION);
        }
    }

    public String encode() {
        String raw = section + "|" + publishedAt + "|" + articleId;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
