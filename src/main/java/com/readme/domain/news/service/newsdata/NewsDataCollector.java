package com.readme.domain.news.service.newsdata;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.api.ApiCollector;
import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.keyword.service.KeywordService;
import com.readme.domain.news.dto.NewsDataArticle;
import com.readme.domain.news.dto.NewsDataCategoryResult;
import com.readme.domain.news.dto.NewsDataQuery;
import com.readme.domain.news.dto.NewsDataResponse;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsDataSkipReason;
import com.readme.domain.news.enums.NewsDataStopReason;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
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
    private final NewsDataFetchWindow fetchWindow;
    private final NewsDataArticleCleaner newsDataArticleCleaner;
    private final NewsDataArticleFilter newsDataArticleFilter;

    @Override
    public String collectorKey() {
        return "NEWSDATA";
    }

    @Override
    public CollectResult collect(ApiCollectContext context) {
        List<NewsDataCategoryResult> results = collectCategories(context);

        if (!results.isEmpty() && results.getLast().stopReason().equals(NewsDataStopReason.ACCESS_DENIED)) {
            throw new BusinessException(ErrorCode.NEWSDATA_UNAUTHORIZED_EXCEPTION);
        }

        return toCollectResult(results);
    }

    List<NewsDataCategoryResult> collectCategories(ApiCollectContext context) {
        NewsDataCreditBudget budget = new NewsDataCreditBudget();
        List<NewsDataCategoryResult> results = new ArrayList<>();
        LocalDateTime fromDate = fetchWindow.fromDate(Optional.empty());

        for (Category category : Category.values()) {
            Optional<String> newsDataCategory = newsDataProperties.newsDataCategoryOf(category);
            if (newsDataCategory.isEmpty()) {
                continue;
            }

            NewsDataCategoryResult result =
                    collectCategory(context, category, newsDataCategory.get(), fromDate, budget);
            results.add(result);
            log.info(
                    "NewsData.io 카테고리 수집 끝: category={}, usedCredits={}, fetchedArticles={}, skipped={}, stopReason={}",
                    result.category(),
                    result.usedCredits(),
                    result.fetchedArticles(),
                    result.skipped(),
                    result.stopReason());

            if (result.stopReason().isStopsRun()) {
                break;
            }

            budget.startNextCategory();
        }

        return results;
    }

    private CollectResult toCollectResult(List<NewsDataCategoryResult> results) {
        int duplicate = 0;
        int skipped = 0;

        for (NewsDataCategoryResult result : results) {
            for (Map.Entry<NewsDataSkipReason, Integer> entry : result.skipped().entrySet()) {
                if (entry.getKey().isDuplicate()) {
                    duplicate += entry.getValue();
                } else {
                    skipped += entry.getValue();
                }
            }
        }
        return new CollectResult(0, duplicate, skipped);
    }

    private NewsDataCategoryResult collectCategory(
            ApiCollectContext context,
            Category category,
            String newsDataCategory,
            LocalDateTime fromDate,
            NewsDataCreditBudget budget) {
        List<String> words = keywordService.findCollectWords(category);
        NewsDataQuery query = NewsDataQuery.of(newsDataCategory, newsDataProperties.language(), words, fromDate);
        String page = null;
        int fetched = 0;
        Map<NewsDataSkipReason, Integer> skipped = new EnumMap<>(NewsDataSkipReason.class);

        while (true) {
            Optional<NewsDataStopReason> budgetStop = budget.checkBeforeRequest();
            if (budgetStop.isPresent()) {
                return result(category, budget, fetched, budgetStop.get(), skipped);
            }

            Optional<NewsDataStopReason> quotaStop = quotaGate.acquire(context);
            if (quotaStop.isPresent()) {
                return result(category, budget, fetched, quotaStop.get(), skipped);
            }

            budget.use();

            NewsDataResponse response;
            try {
                response = newsDataClient.fetchNews(query, page);
            } catch (BusinessException e) {
                Optional<NewsDataStopReason> errorStop = NewsDataStopReason.fromError(e.getErrorCode());

                if (errorStop.isPresent()) {
                    return result(category, budget, fetched, errorStop.get(), skipped);
                }

                waiter.waitFor(Duration.ofMinutes(15));
                continue;
            }

            fetched += response.results().size();

            for (NewsDataArticle raw : response.results()) {
                NewsDataArticle article = newsDataArticleCleaner.clean(raw);
                Optional<NewsDataSkipReason> skip = newsDataArticleFilter.check(article);

                if (skip.isPresent()) {
                    skipped.merge(skip.get(), 1, Integer::sum);
                }
            }

            if (response.nextPage() == null) {
                return result(category, budget, fetched, NewsDataStopReason.NO_NEXT_PAGE, skipped);
            }
            page = response.nextPage();
        }
    }

    private NewsDataCategoryResult result(
            Category category,
            NewsDataCreditBudget budget,
            int fetched,
            NewsDataStopReason reason,
            Map<NewsDataSkipReason, Integer> skipped) {
        return new NewsDataCategoryResult(category, budget.categoryUsed(), fetched, reason, skipped);
    }
}
