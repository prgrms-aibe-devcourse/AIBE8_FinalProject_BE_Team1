package com.readme.domain.news.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

public record NewsDataArticle(
        String id,
        String title,
        String url,
        @JsonProperty("meta_description") String metaDescription,
        @JsonProperty("published_at") String publishedAt,
        String language,
        List<String> category,
        Boolean duplicate,
        Source source) {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public record Source(String name, String url) {}

    public LocalDateTime toSeoulPublishedAt() {
        if (publishedAt == null) {
            throw invalidPublishedAt();
        }
        try {
            OffsetDateTime utcPublishedAt = OffsetDateTime.parse(publishedAt);
            if (!ZoneOffset.UTC.equals(utcPublishedAt.getOffset())) {
                throw invalidPublishedAt();
            }
            return utcPublishedAt.atZoneSameInstant(SEOUL).toLocalDateTime();
        } catch (DateTimeParseException e) {
            throw invalidPublishedAt();
        }
    }

    private BusinessException invalidPublishedAt() {
        return new BusinessException(
                ErrorCode.NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION,
                Map.of("id", String.valueOf(id), "publishedAt", String.valueOf(publishedAt)));
    }
}
