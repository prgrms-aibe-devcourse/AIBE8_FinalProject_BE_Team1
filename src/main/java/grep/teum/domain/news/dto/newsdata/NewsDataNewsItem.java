package grep.teum.domain.news.dto.newsdata;

import java.time.LocalDateTime;

public record NewsDataNewsItem(
        Long articleId,
        String title,
        String summary,
        String publisherName,
        String publisherDomain,
        LocalDateTime publishedAt) {}
