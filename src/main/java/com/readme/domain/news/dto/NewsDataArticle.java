package com.readme.domain.news.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

public record NewsDataArticle(
        @JsonProperty("article_id") String articleId,
        String title,
        String link,
        String description,
        String pubDate,
        String pubDateTZ,

        @JsonProperty("source_name") String sourceName,

        @JsonProperty("source_url") String sourceUrl,
        String language,
        List<String> category,
        Boolean duplicate) {

    private static final String UTC = "UTC";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter PUB_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public LocalDateTime toSeoulPublishedAt() {

        if (!UTC.equals(pubDateTZ) || pubDate == null) {
            throw invalidPublishedAt();
        }

        try {
            return LocalDateTime.parse(pubDate, PUB_DATE_FORMAT)
                    .atOffset(ZoneOffset.UTC)
                    .atZoneSameInstant(SEOUL)
                    .toLocalDateTime();
        } catch (DateTimeParseException e) {
            throw invalidPublishedAt();
        }
    }

    private BusinessException invalidPublishedAt() {
        return new BusinessException(
                ErrorCode.NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION,
                Map.of(
                        "articleId",
                        String.valueOf(articleId),
                        "pubDate",
                        String.valueOf(pubDate),
                        "pubDateTZ",
                        String.valueOf(pubDateTZ)));
    }
}
