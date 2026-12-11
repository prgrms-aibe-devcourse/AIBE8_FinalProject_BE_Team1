package com.readme.domain.collect.rss;

import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.collect.entity.Article;
import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.repository.ArticleRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RssCollector {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int GUID_MAX_LENGTH = 500;
    private static final int TITLE_MAX_LENGTH = 500;
    private static final int LINK_MAX_LENGTH = 1000;

    private final RssReader rssReader;
    private final ArticleRepository articleRepository;

    private static boolean storable(FeedItem item) {
        return fits(item.guid(), GUID_MAX_LENGTH)
                && fits(item.title(), TITLE_MAX_LENGTH)
                && fits(item.link(), LINK_MAX_LENGTH);
    }

    private static boolean fits(String value, int maxLength) {
        return value != null && !value.isBlank() && value.codePointCount(0, value.length()) <= maxLength;
    }

    private static Article toArticle(Long sourceId, FeedItem item, String summary) {
        LocalDateTime publishedAt = item.publishedAt() != null ? item.publishedAt() : LocalDateTime.now(SEOUL);
        return new Article(sourceId, item.guid(), item.title(), summary, item.link(), publishedAt);
    }

    public CollectResult collect(Source source, List<Long> newArticleIds) {
        List<FeedItem> items = rssReader.read(source.getUrl());
        Set<String> savedGuids = findSavedGuids(source.getId(), items);
        int saved = 0;
        int duplicate = 0;
        int skipped = 0;
        for (FeedItem item : items) {
            if (savedGuids.contains(item.guid())) {
                duplicate++;
                continue;
            }
            String summary = SummaryCleaner.clean(item.summary(), source.getSummaryMaxLength());
            if (summary == null || !storable(item)) {
                skipped++;
                continue;
            }
            try {
                Article article = articleRepository.save(toArticle(source.getId(), item, summary));
                newArticleIds.add(article.getId());
                saved++;
            } catch (DataIntegrityViolationException e) {
                // 중복 검사 뒤 다른 수집이 같은 글을 먼저 저장한 경우
                duplicate++;
            }
        }
        return new CollectResult(saved, duplicate, skipped);
    }

    private Set<String> findSavedGuids(Long sourceId, List<FeedItem> items) {
        List<String> guids =
                items.stream().map(FeedItem::guid).filter(Objects::nonNull).toList();
        if (guids.isEmpty()) return Set.of();
        return articleRepository.findSavedGuids(sourceId, guids);
    }
}
