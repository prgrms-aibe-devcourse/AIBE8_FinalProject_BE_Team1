package com.readme.domain.news.dto;

import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsDataStopReason;

public record NewsDataCategoryResult(
        Category category, int usedCredits, int fetchedArticles, NewsDataStopReason stopReason) {}
