package com.readme.domain.news.service.newsdata;

import com.readme.domain.news.enums.NewsDataStopReason;
import java.util.Optional;

public class NewsDataCreditBudget {

    private static final int RUN_LIMIT = 100;
    private static final int CATEGORY_LIMIT = 20;

    private int runUsed;
    private int categoryUsed;

    public Optional<NewsDataStopReason> checkBeforeRequest() {

        if (runUsed >= RUN_LIMIT) {
            return Optional.of(NewsDataStopReason.RUN_CREDIT_EXHAUSTED);
        }
        if (categoryUsed >= CATEGORY_LIMIT) {
            return Optional.of(NewsDataStopReason.CATEGORY_CREDIT_EXHAUSTED);
        }

        return Optional.empty();
    }

    public void use() {
        runUsed++;
        categoryUsed++;
    }

    public void startNextCategory() {
        categoryUsed = 0;
    }

    public int categoryUsed() {
        return categoryUsed;
    }
}
