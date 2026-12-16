package com.readme.domain.news.enums;

import com.readme.domain.keyword.dto.KeywordMatchResult;
import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NewsFeed {
    ETODAY("이투데이", "etoday.co.kr", true),
    TECHCRUNCH("TechCrunch", "techcrunch.com", false);

    private final String publisherName;
    private final String publisherDomain;
    private final boolean requiresCollectKeyword;

    public static int sectionOf(String publisherDomain) {
        return ETODAY.getPublisherDomain().equals(publisherDomain) ? 0 : 1;
    }

    public static Optional<String> hostOf(String url) {
        if (url == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(URI.create(url).getHost()).map(host -> host.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public static Optional<NewsFeed> fromLink(String link) {
        return hostOf(link)
                .flatMap(host -> Arrays.stream(values())
                        .filter(feed -> host.equals(feed.publisherDomain) || host.endsWith("." + feed.publisherDomain))
                        .findFirst());
    }

    public boolean canBecomeNews(KeywordMatchResult matchResult) {
        return !requiresCollectKeyword || matchResult.hasCollectKeyword();
    }

    public Set<Category> toCategories(KeywordMatchResult matchResult) {
        if (matchResult.categories().isEmpty()) {
            return Set.of(Category.ETC);
        }
        return matchResult.categories();
    }
}
