package grep.teum.domain.news.dto;

import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsDataSkipReason;
import grep.teum.domain.news.enums.NewsDataStopReason;
import java.util.Map;

public record NewsDataCategoryResult(
        Category category,
        int usedCredits,
        int fetchedArticles,
        int saved,
        NewsDataStopReason stopReason,
        Map<NewsDataSkipReason, Integer> skipped) {}
