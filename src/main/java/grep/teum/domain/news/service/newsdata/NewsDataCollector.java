package grep.teum.domain.news.service.newsdata;

import grep.teum.domain.collect.api.ApiCollectContext;
import grep.teum.domain.collect.api.ApiCollector;
import grep.teum.domain.collect.dto.CollectResult;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.news.dto.newsdata.NewsDataArticle;
import grep.teum.domain.news.dto.newsdata.NewsDataCategoryResult;
import grep.teum.domain.news.dto.newsdata.NewsDataQuery;
import grep.teum.domain.news.dto.newsdata.NewsDataResponse;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsDataSkipReason;
import grep.teum.domain.news.enums.NewsDataStopReason;
import grep.teum.domain.news.service.NewsListCache;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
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

    public static final String COLLECTOR_KEY = "NEWSDATA";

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
    private final NewsDataCollectDetailService newsDataCollectDetailService;

    @Override
    public String collectorKey() {
        return COLLECTOR_KEY;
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
            newsListCache.evict(Block.REALTIME);
        }
    }

    List<NewsDataCategoryResult> collectCategories(ApiCollectContext context) {
        NewsDataCreditBudget budget = new NewsDataCreditBudget();
        List<NewsDataCategoryResult> results = new ArrayList<>();
        LocalDateTime fromDate = fetchWindow.fromDate();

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
            recordDetail(context, result);

            if (result.stopReason().isStopsRun()) {
                break;
            }

            budget.startNextCategory();
        }

        return results;
    }

    private void recordDetail(ApiCollectContext context, NewsDataCategoryResult result) {
        try {
            newsDataCollectDetailService.record(context.collectLogId(), result);
        } catch (RuntimeException e) {
            log.warn(
                    "NewsData.io 수집 기록 저장 실패: collectLogId={}, category={}",
                    context.collectLogId(),
                    result.category(),
                    e);
        }
    }

    private CollectResult toCollectResult(List<NewsDataCategoryResult> results) {
        int saved = 0;
        int duplicate = 0;
        int skipped = 0;

        for (NewsDataCategoryResult result : results) {
            saved += result.saved();
            duplicate += result.duplicateCount();
            skipped += result.skippedCount();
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

            boolean reachedSaved = false;
            for (NewsDataArticle raw : response.results()) {
                NewsDataArticle article = newsDataArticleCleaner.clean(raw);
                Optional<NewsDataSkipReason> skip = newsDataArticleFilter.check(article);

                if (skip.isPresent()) {
                    skipped.merge(skip.get(), 1, Integer::sum);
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
