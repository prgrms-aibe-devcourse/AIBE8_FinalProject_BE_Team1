package grep.teum.domain.news.service;

import grep.teum.domain.collect.dto.SourceInfo;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.collect.service.SourceService;
import grep.teum.domain.news.repository.ArticleCategoryRepository;
import grep.teum.domain.news.repository.NewsArticleRepository;
import grep.teum.domain.news.repository.NewsTagRepository;
import grep.teum.domain.news.service.event.NewsEventService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NewsCleanupService {

    private final NewsTagRepository newsTagRepository;
    private final ArticleCategoryRepository articleCategoryRepository;
    private final NewsArticleRepository newsArticleRepository;
    private final SourceService sourceService;
    private final ArticleService articleService;
    private final NewsEventService newsEventService;

    @Transactional
    public int deletePublishedBefore(LocalDateTime cutoff) {
        newsTagRepository.deleteAllPublishedBefore(cutoff);
        articleCategoryRepository.deleteAllPublishedBefore(cutoff);
        newsArticleRepository.deleteAllPublishedBefore(cutoff);
        newsEventService.reselectRepresentatives();
        newsEventService.deleteEmptyEvents();

        int deleted = 0;

        for (SourceInfo source : sourceService.findEnabledSources(SourceDomain.NEWS)) {
            deleted += articleService.deleteArticlesPublishedBefore(source.id(), cutoff);
        }
        return deleted;
    }
}
