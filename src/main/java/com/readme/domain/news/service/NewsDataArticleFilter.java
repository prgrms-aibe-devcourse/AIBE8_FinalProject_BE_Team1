package com.readme.domain.news.service;

import static com.readme.domain.news.enums.NewsDataSkipReason.*;

import com.readme.domain.news.dto.NewsDataArticle;
import com.readme.domain.news.enums.NewsDataSkipReason;
import com.readme.domain.news.enums.NewsFeed;
import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class NewsDataArticleFilter {

    public Optional<NewsDataSkipReason> check(NewsDataArticle article) {
        if (article.metaDescription() == null || article.metaDescription().isBlank()) {
            return Optional.of(NO_SUMMARY);
        }

        Optional<String> host = hostOf(article.url());

        if (host.isEmpty()) {
            return Optional.of(INVALID_LINK);
        }

        if (isRssSourceDomain(host.get())) {
            return Optional.of(RSS_SOURCE_DOMAIN);
        }

        return Optional.empty();
    }

    private boolean isRssSourceDomain(String host) {
        for (NewsFeed feed : NewsFeed.values()) {
            String domain = feed.getPublisherDomain();

            if (host.equals(domain) || host.endsWith("." + domain)) {
                return true;
            }
        }
        return false;
    }

    private Optional<String> hostOf(String url) {
        if (url == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(URI.create(url).getHost()).map(host -> host.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
