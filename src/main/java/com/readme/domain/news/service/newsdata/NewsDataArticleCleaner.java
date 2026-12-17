package com.readme.domain.news.service.newsdata;

import com.readme.domain.collect.rss.SummaryCleaner;
import com.readme.domain.news.dto.NewsDataArticle;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class NewsDataArticleCleaner {

    public String removeTrackingParams(String url) {
        UriComponents uri = UriComponentsBuilder.fromUriString(url).build();

        MultiValueMap<String, String> kept = new LinkedMultiValueMap<>();
        uri.getQueryParams().forEach((name, values) -> {
            if (!name.startsWith("utm_")) {
                kept.put(name, values);
            }
        });

        return UriComponentsBuilder.fromUriString(url)
                .replaceQueryParams(kept)
                .build()
                .toUriString();
    }

    public NewsDataArticle clean(NewsDataArticle article) {
        return new NewsDataArticle(
                article.id(),
                cleanTitle(article.title()),
                article.url(),
                SummaryCleaner.clean(article.metaDescription(), null),
                article.publishedAt(),
                article.language(),
                article.category(),
                article.duplicate(),
                article.source());
    }

    public String cleanTitle(String title) {
        if (title == null) {
            return null;
        }
        return Jsoup.parse(title).text().strip();
    }
}
