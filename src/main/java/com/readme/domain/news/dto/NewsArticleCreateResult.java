package com.readme.domain.news.dto;

import com.readme.domain.news.entity.Category;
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
