package com.readme.domain.news.service;

import com.readme.domain.keyword.dto.KeywordMatchResult;
import com.readme.domain.keyword.service.KeywordService;
import com.readme.domain.news.dto.NewsArticleCreateResult;
import com.readme.domain.news.dto.NewsDataNewsItem;
import com.readme.domain.news.dto.RssNewsItem;
import com.readme.domain.news.entity.ArticleCategory;
import com.readme.domain.news.entity.NewsArticle;
import com.readme.domain.news.entity.NewsTag;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsFeed;
import com.readme.domain.news.mapper.NewsMapper;
import com.readme.domain.news.repository.ArticleCategoryRepository;
import com.readme.domain.news.repository.NewsArticleRepository;
import com.readme.domain.news.repository.NewsTagRepository;
import java.util.Set;
import java.util.function.Predicate;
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
    private final NewsMapper newsMapper;

    @Transactional
    public NewsArticleCreateResult createNewsArticle(NewsFeed feed, RssNewsItem item) {
        NewsArticle newsArticle = newsMapper.toNewsArticle(feed, item);
        return register(newsArticle, item.title(), item.summary(), feed::canBecomeNews);
    }

    @Transactional
    public NewsArticleCreateResult createNewsDataArticle(NewsDataNewsItem item) {
        NewsArticle newsArticle = newsMapper.toNewsArticle(item);
        return register(newsArticle, item.title(), item.summary(), matchResult -> true);
    }

    private NewsArticleCreateResult register(
            NewsArticle newsArticle, String title, String summary, Predicate<KeywordMatchResult> canBecomeNews) {
        if (newsArticleRepository.existsById(newsArticle.getArticleId())) {
            return NewsArticleCreateResult.skipped();
        }

        KeywordMatchResult matchResult = keywordService.match(title, summary);
        if (!canBecomeNews.test(matchResult)) {
            return NewsArticleCreateResult.excluded();
        }

        NewsArticle savedArticle = newsArticleRepository.save(newsArticle);
        Set<Category> categories = toCategories(matchResult);

        articleCategoryRepository.saveAll(categories.stream()
                .map(category -> new ArticleCategory(savedArticle, category))
                .toList());

        newsTagRepository.saveAll(matchResult.keywordIds().stream()
                .map(keywordId -> new NewsTag(savedArticle, keywordId))
                .toList());
        return NewsArticleCreateResult.saved(categories);
    }

    private Set<Category> toCategories(KeywordMatchResult matchResult) {
        if (matchResult.categories().isEmpty()) {
            return Set.of(Category.ETC);
        }
        return matchResult.categories();
    }
}
