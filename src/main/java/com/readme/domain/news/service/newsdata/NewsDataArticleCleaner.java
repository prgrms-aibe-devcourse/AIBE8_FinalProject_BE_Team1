package com.readme.domain.news.service.newsdata;

import com.readme.domain.collect.rss.SummaryCleaner;
import com.readme.domain.news.dto.NewsDataArticle;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

@Component
public class NewsDataArticleCleaner {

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
