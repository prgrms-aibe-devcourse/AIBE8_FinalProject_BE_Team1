package grep.teum.domain.news.service.newsdata;

import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.news.dto.newsdata.NewsDataArticle;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.mapper.NewsMapper;
import grep.teum.domain.news.service.NewsArticleService;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NewsDataArticleSaver {

    private final ArticleService articleService;
    private final NewsArticleService newsArticleService;
    private final NewsMapper newsMapper;

    @Transactional
    public boolean save(Long sourceId, NewsDataArticle article, Category searchedCategory) {
        Optional<Long> articleId = articleService.saveIfAbsent(newsMapper.toArticleSaveRequest(sourceId, article));
        if (articleId.isEmpty()) {
            articleService
                    .findArticleId(sourceId, article.id())
                    .ifPresent(savedId -> newsArticleService.addCategory(savedId, searchedCategory));
            return false;
        }
        newsArticleService.createNewsDataArticle(
                newsMapper.toNewsDataNewsItem(articleId.get(), article), searchedCategory);
        return true;
    }
}
