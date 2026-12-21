package grep.teum.domain.news.dto;

import grep.teum.domain.news.enums.Category;
import java.util.Set;

public record NewsArticleCreateResult(Status status, Set<Category> categories) {

    public enum Status {
        SAVED,
        SKIPPED,
        EXCLUDED
    }

    public static NewsArticleCreateResult saved(Set<Category> categories) {
        return new NewsArticleCreateResult(Status.SAVED, categories);
    }

    public static NewsArticleCreateResult skipped() {
        return new NewsArticleCreateResult(Status.SKIPPED, Set.of());
    }

    public static NewsArticleCreateResult excluded() {
        return new NewsArticleCreateResult(Status.EXCLUDED, Set.of());
    }
}
