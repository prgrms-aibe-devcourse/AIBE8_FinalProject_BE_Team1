package com.readme.domain.news.service;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.api.ApiCollector;
import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.keyword.service.KeywordService;
import com.readme.domain.news.dto.NewsDataQuery;
import com.readme.domain.news.dto.NewsDataResponse;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsDataStopReason;
import com.readme.global.exception.BusinessException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NewsDataCollector implements ApiCollector {

    private final NewsDataProperties newsDataProperties;
    private final KeywordService keywordService;
    private final NewsDataClient newsDataClient;
    private final NewsDataQuotaGate quotaGate;
    private final NewsDataWaiter waiter;

    @Override
    public String collectorKey() {
        return "NEWSDATA";
    }

    @Override
    public CollectResult collect(ApiCollectContext context) {
        NewsDataCreditBudget budget = new NewsDataCreditBudget();

        for (Category category : Category.values()) {
            Optional<String> newsDataCategory = newsDataProperties.newsDataCategoryOf(category);
            if (newsDataCategory.isEmpty()) {
                continue;
            }

            NewsDataStopReason reason = collectCategory(context, category, newsDataCategory.get(), budget);
            log.info("NewsData.io 카테고리 수집 끝: category={}, reason={}", category, reason);

            if (reason.isStopsRun()) {
                break;
            }

            budget.startNextCategory();
        }

        return new CollectResult(0, 0, 0);
    }

    private NewsDataStopReason collectCategory(
            ApiCollectContext context, Category category, String newsDataCategory, NewsDataCreditBudget budget) {
        List<String> words = keywordService.findCollectWords(category);
        NewsDataQuery query = NewsDataQuery.of(newsDataCategory, newsDataProperties.language(), words);
        String page = null;

        while (true) {
            Optional<NewsDataStopReason> budgetStop = budget.checkBeforeRequest();
            if (budgetStop.isPresent()) {
                return budgetStop.get();
            }

            Optional<NewsDataStopReason> quotaStop = quotaGate.acquire(context);
            if (quotaStop.isPresent()) {
                return quotaStop.get();
            }

            budget.use();

            NewsDataResponse response;
            try {
                response = newsDataClient.fetchNews(query, page);
            } catch (BusinessException e) {
                Optional<NewsDataStopReason> errorStop = NewsDataStopReason.fromError(e.getErrorCode());

                if (errorStop.isPresent()) {
                    return errorStop.get();
                }

                waiter.waitFor(Duration.ofMinutes(15));
                continue;
            }

            if (response.nextPage() == null) {
                return NewsDataStopReason.NO_NEXT_PAGE;
            }
            page = response.nextPage();
        }
    }
}
