package grep.teum.domain.news.service;

import grep.teum.domain.collect.service.CollectLogService;
import grep.teum.domain.keyword.service.SubscriptionService;
import grep.teum.domain.news.dto.NewsCursor;
import grep.teum.domain.news.dto.NewsListRow;
import grep.teum.domain.news.dto.response.NewsCategoryResponse;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.dto.response.NewsSubscribedBlockResponse;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsFeed;
import grep.teum.domain.news.mapper.NewsMapper;
import grep.teum.domain.news.repository.NewsArticleRepository;
import grep.teum.domain.news.service.newsdata.NewsDataCollector;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NewsListService {

    private static final int PAGE_SIZE = 20;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration BASELINE_FALLBACK = Duration.ofDays(3);
    private static final Duration REALTIME_DELAY = Duration.ofHours(12);
    private static final int BLOCK_SIZE = 5;

    private final NewsArticleRepository newsArticleRepository;
    private final NewsMapper newsMapper;
    private final NewsListCache newsListCache;
    private final CollectLogService collectLogService;
    private final SubscriptionService subscriptionService;

    public List<NewsCategoryResponse> getCategories() {
        return newsMapper.toCategoryResponseList(List.of(Category.values()));
    }

    public CursorResponse<NewsResponse> getNews(Category category, Block block, String cursorValue) {
        if (cursorValue == null || cursorValue.isBlank()) {
            return newsListCache.getOrLoad(category, block, () -> load(category, block, NewsCursor.first()));
        }
        return load(category, block, NewsCursor.decode(cursorValue));
    }

    public CursorResponse<NewsResponse> getSubscribedNews(Long memberId, String cursorValue) {
        List<Long> keywordIds = subscriptionService.findSubscribedKeywordIds(memberId);
        if (keywordIds.isEmpty()) {
            return CursorResponse.empty();
        }

        NewsCursor cursor = NewsCursor.decode(cursorValue);
        List<NewsListRow> rows = newsArticleRepository.findSubscribed(
                keywordIds, cursor.publishedAt(), cursor.articleId(), Limit.of(PAGE_SIZE + 1));

        return toCursorResponse(rows, this::subscribedNextCursor);
    }

    public List<NewsSubscribedBlockResponse> getSubscribedBlocks(Long memberId) {
        NewsCursor first = NewsCursor.first();
        return subscriptionService.getMySubscriptions(memberId).subscriptions().stream()
                .map(keyword -> new NewsSubscribedBlockResponse(
                        keyword.keywordId(),
                        keyword.word(),
                        newsArticleRepository.countSubscribed(keyword.keywordId()),
                        newsMapper.toResponseList(newsArticleRepository.findSubscribed(
                                List.of(keyword.keywordId()),
                                first.publishedAt(),
                                first.articleId(),
                                Limit.of(BLOCK_SIZE)))))
                .toList();
    }

    public CursorResponse<NewsResponse> getKeywordNews(Long memberId, Long keywordId, String cursorValue) {
        NewsCursor cursor = NewsCursor.decode(cursorValue);

        if (!subscriptionService.isSubscribed(memberId, keywordId)) {
            throw new BusinessException(ErrorCode.SUBSCRIPTION_NOT_FOUND_EXCEPTION);
        }

        List<NewsListRow> rows = newsArticleRepository.findSubscribed(
                List.of(keywordId), cursor.publishedAt(), cursor.articleId(), Limit.of(PAGE_SIZE + 1));

        return toCursorResponse(rows, this::subscribedNextCursor);
    }

    private String subscribedNextCursor(NewsListRow last) {
        return new NewsCursor(0, last.publishedAt(), last.articleId()).encode();
    }

    private CursorResponse<NewsResponse> load(Category category, Block block, NewsCursor cursor) {
        List<NewsListRow> rows = findRows(category, block, cursor);
        return toCursorResponse(rows, last -> nextCursor(block, last));
    }

    private CursorResponse<NewsResponse> toCursorResponse(
            List<NewsListRow> rows, Function<NewsListRow, String> nextCursorOf) {
        boolean hasNext = rows.size() > PAGE_SIZE;
        List<NewsListRow> page = hasNext ? rows.subList(0, PAGE_SIZE) : rows;

        List<NewsResponse> items = newsMapper.toResponseList(page);
        String nextCursor = hasNext ? nextCursorOf.apply(page.getLast()) : null;
        return CursorResponse.of(items, nextCursor, hasNext);
    }

    private List<NewsListRow> findRows(Category category, Block block, NewsCursor cursor) {
        Limit limit = Limit.of(PAGE_SIZE + 1);
        if (block == Block.REALTIME) {
            return newsArticleRepository.findRealtimeBlock(
                    block,
                    category,
                    realtimeBaseline(),
                    NewsFeed.ETODAY.getPublisherDomain(),
                    cursor.section(),
                    cursor.publishedAt(),
                    cursor.articleId(),
                    limit);
        }
        return newsArticleRepository.findNewsBlock(block, category, cursor.publishedAt(), cursor.articleId(), limit);
    }

    private String nextCursor(Block block, NewsListRow last) {
        int section = block == Block.REALTIME ? NewsFeed.sectionOf(last.publisherDomain()) : 0;
        return new NewsCursor(section, last.publishedAt(), last.articleId()).encode();
    }

    private LocalDateTime realtimeBaseline() {
        return collectLogService
                .findLastSuccessStartedAt(NewsDataCollector.COLLECTOR_KEY)
                .map(lastSuccess -> lastSuccess.minus(REALTIME_DELAY))
                .orElseGet(() -> LocalDateTime.now(SEOUL).minus(BASELINE_FALLBACK));
    }
}
