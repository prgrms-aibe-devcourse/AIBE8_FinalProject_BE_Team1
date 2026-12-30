package grep.teum.domain.news.service;

import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.keyword.dto.KeywordMatchResult;
import grep.teum.domain.keyword.service.KeywordMatcher;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.news.dto.NewsArticleCreateResult;
import grep.teum.domain.news.dto.RssNewsItem;
import grep.teum.domain.news.dto.newsdata.NewsDataNewsItem;
import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.entity.NewsTag;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsFeed;
import grep.teum.domain.news.mapper.NewsMapper;
import grep.teum.domain.news.repository.ArticleCategoryRepository;
import grep.teum.domain.news.repository.NewsArticleRepository;
import grep.teum.domain.news.repository.NewsTagRepository;
import grep.teum.domain.news.service.event.NewsEventService;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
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
    private final ArticleService articleService;
    private final NewsEventService newsEventService;
    private final NewsMapper newsMapper;

    @Transactional
    public NewsArticleCreateResult createNewsArticle(NewsFeed feed, RssNewsItem item) {
        NewsArticle newsArticle = newsMapper.toNewsArticle(feed, item);
        return register(newsArticle, item.title(), item.summary(), Set.of(), feed::canBecomeNews);
    }

    @Transactional
    public NewsArticleCreateResult createNewsDataArticle(NewsDataNewsItem item, Category searchedCategory) {
        NewsArticle newsArticle = newsMapper.toNewsArticle(item);
        return register(newsArticle, item.title(), item.summary(), Set.of(searchedCategory), matchResult -> true);
    }

    @Transactional
    public void addCategory(Long articleId, Category category) {
        newsArticleRepository
                .findById(articleId)
                .filter(newsArticle -> !articleCategoryRepository.existsByArticleAndCategory(newsArticle, category))
                .ifPresent(newsArticle ->
                        articleCategoryRepository.save(newsMapper.toArticleCategory(newsArticle, category)));
    }

    @Transactional
    public int tagSavedArticles(Long keywordId, LocalDateTime publishedFrom) {
        KeywordMatcher matcher = keywordService.getMatcherOf(keywordId);
        Map<Long, NewsArticle> newsArticlesById =
                newsArticleRepository.findAllByPublishedAtGreaterThanEqual(publishedFrom).stream()
                        .collect(Collectors.toMap(NewsArticle::getArticleId, Function.identity()));

        List<NewsTag> tags = articleService.findArticleContents(List.copyOf(newsArticlesById.keySet())).stream()
                .filter(content -> matcher.matches(content.title(), content.summary()))
                .map(content -> newsMapper.toNewsTag(newsArticlesById.get(content.id()), keywordId))
                .toList();
        return newsTagRepository.saveAll(tags).size();
    }

    private NewsArticleCreateResult register(
            NewsArticle newsArticle,
            String title,
            String summary,
            Set<Category> searchedCategories,
            Predicate<KeywordMatchResult> canBecomeNews) {
        if (newsArticleRepository.existsById(newsArticle.getArticleId())) {
            return NewsArticleCreateResult.skipped();
        }

        KeywordMatchResult matchResult = keywordService.match(title, summary);
        if (!canBecomeNews.test(matchResult)) {
            return NewsArticleCreateResult.excluded();
        }

        newsEventService.assign(newsArticle, title, summary);
        NewsArticle savedArticle = newsArticleRepository.save(newsArticle);
        Set<Category> categories = toCategories(matchResult, searchedCategories);

        articleCategoryRepository.saveAll(categories.stream()
                .map(category -> newsMapper.toArticleCategory(savedArticle, category))
                .toList());

        newsTagRepository.saveAll(matchResult.keywordIds().stream()
                .map(keywordId -> newsMapper.toNewsTag(savedArticle, keywordId))
                .toList());
        return NewsArticleCreateResult.saved(categories);
    }

    private Set<Category> toCategories(KeywordMatchResult matchResult, Set<Category> searchedCategories) {
        Set<Category> categories = new HashSet<>(matchResult.categories());
        categories.addAll(searchedCategories);
        return categories.isEmpty() ? Set.of(Category.ETC) : categories;
    }
}
