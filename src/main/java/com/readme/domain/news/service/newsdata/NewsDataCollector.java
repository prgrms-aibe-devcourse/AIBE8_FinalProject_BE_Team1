package com.readme.domain.news.service.newsdata;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.api.ApiCollector;
import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.collect.service.ArticleService;
import com.readme.domain.keyword.service.KeywordService;
import com.readme.domain.news.dto.NewsDataArticle;
import com.readme.domain.news.dto.NewsDataCategoryResult;
import com.readme.domain.news.dto.NewsDataQuery;
import com.readme.domain.news.dto.NewsDataResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsDataSkipReason;
import com.readme.domain.news.enums.NewsDataStopReason;
import com.readme.domain.news.service.NewsListCache;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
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
    private final NewsDataArticleSaver articleSaver;
    private final ArticleService articleService;
    private final NewsListCache newsListCache;

    @Override
    public String collectorKey() {
        return "NEWSDATA";
    }

    @Override
    public CollectResult collect(ApiCollectContext context) {
        try {
            List<NewsDataCategoryResult> results = collectCategories(context);

            if (!results.isEmpty() && results.getLast().stopReason().equals(NewsDataStopReason.ACCESS_DENIED)) {
                throw new BusinessException(ErrorCode.NEWSDATA_UNAUTHORIZED_EXCEPTION);
            }
            return toCollectResult(results);
        } finally {
            newsListCache.evict(Block.NEWS);
        }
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
                    "NewsData.io 카테고리 수집 끝: category={}, usedCredits={}, fetchedArticles={}, saved={}, skipped={}, stopReason={}",
                    result.category(),
                    result.usedCredits(),
                    result.fetchedArticles(),
                    result.saved(),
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
        int saved = 0;
        int duplicate = 0;
        int skipped = 0;

        for (NewsDataCategoryResult result : results) {
            saved += result.saved();
            for (Map.Entry<NewsDataSkipReason, Integer> entry : result.skipped().entrySet()) {
                if (entry.getKey().isDuplicate()) {
                    duplicate += entry.getValue();
                } else {
                    skipped += entry.getValue();
                }
            }
        }
        return new CollectResult(saved, duplicate, skipped);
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
        int saved = 0;
        Map<NewsDataSkipReason, Integer> skipped = new EnumMap<>(NewsDataSkipReason.class);

        while (true) {
            Optional<NewsDataStopReason> budgetStop = budget.checkBeforeRequest();
            if (budgetStop.isPresent()) {
                return result(category, budget, fetched, saved, budgetStop.get(), skipped);
            }

            Optional<NewsDataStopReason> quotaStop = quotaGate.acquire(context);
            if (quotaStop.isPresent()) {
                return result(category, budget, fetched, saved, quotaStop.get(), skipped);
            }

            budget.use();

            NewsDataResponse response;
            try {
                response = newsDataClient.fetchNews(query, page);
            } catch (BusinessException e) {
                Optional<NewsDataStopReason> errorStop = NewsDataStopReason.fromError(e.getErrorCode());

                if (errorStop.isPresent()) {
                    return result(category, budget, fetched, saved, errorStop.get(), skipped);
                }

                waiter.waitFor(Duration.ofMinutes(15));
                continue;
            }

            fetched += response.results().size();

            List<NewsDataArticle> articles = response.results().stream()
                    .map(newsDataArticleCleaner::clean)
                    .toList();

            Set<String> savedGuids = articleService.findSavedGuids(
                    context.sourceId(),
                    articles.stream().map(NewsDataArticle::id).toList());

            boolean reachedSaved = false;
            for (NewsDataArticle article : articles) {
                Optional<NewsDataSkipReason> skip = newsDataArticleFilter.check(article);

                if (skip.isPresent()) {
                    skipped.merge(skip.get(), 1, Integer::sum);
                    continue;
                }

                if (savedGuids.contains(article.id())) {
                    skipped.merge(NewsDataSkipReason.ALREADY_SAVED, 1, Integer::sum);
                    reachedSaved = true;
                    continue;
                }

                if (articleService.existsByLink(article.url())) {
                    skipped.merge(NewsDataSkipReason.SAME_LINK, 1, Integer::sum);
                    continue;
                }

                try {
                    if (articleSaver.save(context.sourceId(), article)) {
                        saved++;
                    } else {
                        skipped.merge(NewsDataSkipReason.ALREADY_SAVED, 1, Integer::sum);
                        reachedSaved = true;
                    }
                } catch (DataIntegrityViolationException e) {
                    if (!articleService.isGuidDuplicate(e)) {
                        throw e;
                    }
                    skipped.merge(NewsDataSkipReason.ALREADY_SAVED, 1, Integer::sum);
                    reachedSaved = true;
                } catch (BusinessException e) {
                    log.warn("NewsData 기사 저장 건너뜀 id={} code={}", article.id(), e.getErrorCode());
                    skipped.merge(NewsDataSkipReason.INVALID_ARTICLE, 1, Integer::sum);
                }
            }

            if (reachedSaved) {
                return result(category, budget, fetched, saved, NewsDataStopReason.REACHED_SAVED, skipped);
            }

            if (response.nextPage() == null) {
                return result(category, budget, fetched, saved, NewsDataStopReason.NO_NEXT_PAGE, skipped);
            }
            page = response.nextPage();
        }
    }

    private NewsDataCategoryResult result(
            Category category,
            NewsDataCreditBudget budget,
            int fetched,
            int saved,
            NewsDataStopReason reason,
            Map<NewsDataSkipReason, Integer> skipped) {
        return new NewsDataCategoryResult(category, budget.categoryUsed(), fetched, saved, reason, skipped);
    }
}
