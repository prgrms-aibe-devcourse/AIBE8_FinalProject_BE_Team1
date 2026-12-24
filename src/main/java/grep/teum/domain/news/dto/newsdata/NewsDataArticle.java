package grep.teum.domain.news.dto.newsdata;

import com.fasterxml.jackson.annotation.JsonProperty;
import grep.teum.domain.news.enums.NewsFeed;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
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
    private static final String WWW_PREFIX = "www.";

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

    public String publisherDomain() {
        String sourceUrl = source == null ? null : source.url();
        String host = NewsFeed.hostOf(sourceUrl)
                .or(() -> NewsFeed.hostOf(url))
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.NEWSDATA_LINK_INVALID_EXCEPTION,
                        Map.of("id", String.valueOf(id), "url", String.valueOf(url))));
        return host.startsWith(WWW_PREFIX) ? host.substring(WWW_PREFIX.length()) : host;
    }

    public String publisherName() {
        if (source == null || source.name() == null || source.name().isBlank()) {
            return publisherDomain();
        }
        return source.name().strip();
    }

    private BusinessException invalidPublishedAt() {
        return new BusinessException(
                ErrorCode.NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION,
                Map.of("id", String.valueOf(id), "publishedAt", String.valueOf(publishedAt)));
    }

    public record Source(String name, String url) {}
}
