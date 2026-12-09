package com.readme.domain.news;

import com.readme.domain.keyword.KeywordService;
import com.readme.domain.keyword.dto.KeywordMatchResult;
import com.readme.domain.news.dto.NewsArticleCreateResult;
import com.readme.domain.news.dto.RssNewsItem;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NewsArticleService {

    private final NewsArticleRepository newsArticleRepository;
    private final ArticleCategoryRepository articleCategoryRepository;
    private final NewsTagRepository newsTagRepository;
    private final KeywordService keywordService;

    @Transactional
    public NewsArticleCreateResult createNewsArticle(NewsFeed feed, RssNewsItem item) {
        if (newsArticleRepository.existsById(item.articleId())) {
            return NewsArticleCreateResult.skipped();
        }

        KeywordMatchResult matchResult = keywordService.match(item.title(), item.summary());
        if (!feed.canBecomeNews(matchResult)) {
            return NewsArticleCreateResult.excluded();
        }

        NewsArticle newsArticle = newsArticleRepository.save(new NewsArticle(
                item.articleId(),
                feed.getPublisherName(),
                feed.getPublisherDomain(),
                Block.REALTIME,
                item.publishedAt()));
        Set<Category> categories = feed.toCategories(matchResult);
        articleCategoryRepository.saveAll(categories.stream()
                .map(category -> new ArticleCategory(newsArticle, category))
                .toList());
        newsTagRepository.saveAll(matchResult.keywordIds().stream()
                .map(keywordId -> new NewsTag(newsArticle, keywordId))
                .toList());
        return NewsArticleCreateResult.saved(categories);
    }
}
