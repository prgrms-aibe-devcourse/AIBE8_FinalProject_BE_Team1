package grep.teum.domain.news.dto.newsdata;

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
        Map<NewsDataSkipReason, Integer> skipped) {

    public int duplicateCount() {
        return countSkipped(true);
    }

    public int skippedCount() {
        return countSkipped(false);
    }

    private int countSkipped(boolean duplicate) {
        return skipped.entrySet().stream()
                .filter(entry -> entry.getKey().isDuplicate() == duplicate)
                .mapToInt(Map.Entry::getValue)
                .sum();
    }
}
