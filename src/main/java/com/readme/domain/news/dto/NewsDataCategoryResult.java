package com.readme.domain.news.dto;

import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsDataSkipReason;
import com.readme.domain.news.enums.NewsDataStopReason;
import java.util.Map;

public record NewsDataCategoryResult(
        Category category,
        int usedCredits,
        int fetchedArticles,
        int saved,
        NewsDataStopReason stopReason,
        Map<NewsDataSkipReason, Integer> skipped) {}
