package grep.teum.domain.news.service;

import grep.teum.domain.keyword.dto.KeywordMatchResult;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.news.dto.NewsArticleCreateResult;
import grep.teum.domain.news.dto.RssNewsItem;
import grep.teum.domain.news.dto.newsdata.NewsDataNewsItem;
import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsFeed;
import grep.teum.domain.news.mapper.NewsMapper;
import grep.teum.domain.news.repository.ArticleCategoryRepository;
import grep.teum.domain.news.repository.NewsArticleRepository;
import grep.teum.domain.news.repository.NewsTagRepository;
import grep.teum.domain.news.service.event.NewsEventService;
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
    private final NewsEventService newsEventService;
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

        newsEventService.assign(newsArticle, title, summary);
        NewsArticle savedArticle = newsArticleRepository.save(newsArticle);
        Set<Category> categories = toCategories(matchResult);

        articleCategoryRepository.saveAll(categories.stream()
                .map(category -> newsMapper.toArticleCategory(savedArticle, category))
                .toList());

        newsTagRepository.saveAll(matchResult.keywordIds().stream()
                .map(keywordId -> newsMapper.toNewsTag(savedArticle, keywordId))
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
