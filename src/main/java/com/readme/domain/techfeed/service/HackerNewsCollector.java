package com.readme.domain.techfeed.service;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.api.ApiCollector;
import com.readme.domain.collect.api.QuotaDecision;
import com.readme.domain.collect.api.QuotaGuard;
import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.techfeed.dto.CollectedHnItem;
import com.readme.domain.techfeed.dto.HnApiItem;
import com.readme.domain.techfeed.dto.HnItemSaveResult;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Hacker News 인기글 10개와 최신글 30개를 받아 hn_item에 저장한다.
 * 호출 한도에 걸리면 예외 없이 받은 만큼만 저장하고 끝낸다 (#63: 한도는 오류가 아니라 예상한 상황).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HackerNewsCollector implements ApiCollector {

    private static final String COLLECTOR_KEY = "HACKER_NEWS";
    private static final int TOP_ITEM_COUNT = 10;
    private static final int NEW_ITEM_COUNT = 30;
    private static final String STORY_TYPE = "story";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final HackerNewsClient hackerNewsClient;
    private final QuotaGuard quotaGuard;
    private final HnItemService hnItemService;

    @Override
    public String collectorKey() {
        return COLLECTOR_KEY;
    }

    @Override
    public CollectResult collect(ApiCollectContext context) {
        CollectRun run = new CollectRun(context);
        List<CollectedHnItem> topItems = run.fetchItems(hackerNewsClient::getTopStoryIds, TOP_ITEM_COUNT);
        // 인기글을 다 받지 못했으면 빈 목록으로 넘겨 지난 순위를 그대로 둔다 (HnItemService.createItems)
        if (run.isQuotaExhausted()) {
            run.discard(topItems);
            topItems = List.of();
        }
        List<CollectedHnItem> newItems = run.fetchItems(hackerNewsClient::getNewStoryIds, NEW_ITEM_COUNT);

        HnItemSaveResult saveResult = hnItemService.createItems(topItems, newItems);
        return new CollectResult(saveResult.savedCount(), saveResult.duplicateCount(), run.getSkippedCount());
    }

    private static boolean isCollectable(HnApiItem item) {
        return STORY_TYPE.equals(item.type())
                && !Boolean.TRUE.equals(item.deleted())
                && !Boolean.TRUE.equals(item.dead())
                && item.title() != null
                && item.time() != null;
    }

    private static CollectedHnItem toCollectedItem(HnApiItem item) {
        LocalDateTime postedAt = LocalDateTime.ofInstant(Instant.ofEpochSecond(item.time()), SEOUL);
        return new CollectedHnItem(item.id(), item.title(), item.url(), postedAt);
    }

    /**
     * 수집 한 번의 상태. 두 목록에 모두 있는 글은 한 번만 부르고, 한도에 걸리면 그 뒤로는 부르지 않는다.
     */
    private class CollectRun {

        private final ApiCollectContext context;
        private final Map<Long, Optional<CollectedHnItem>> fetchedItemsByHnId = new HashMap<>();
        private boolean quotaExhausted;
        private int skippedCount;

        CollectRun(ApiCollectContext context) {
            this.context = context;
        }

        List<CollectedHnItem> fetchItems(Function<String, List<Long>> storyIdsRequest, int itemCount) {
            if (quotaExhausted || !acquireQuota()) {
                return List.of();
            }
            List<Long> hnIds = storyIdsRequest.apply(context.url()).stream()
                    .limit(itemCount)
                    .toList();
            List<CollectedHnItem> items = new ArrayList<>();
            for (Long hnId : hnIds) {
                Optional<CollectedHnItem> item = fetchItem(hnId);
                if (quotaExhausted) {
                    break;
                }
                item.ifPresentOrElse(items::add, () -> skippedCount++);
            }
            return items;
        }

        private Optional<CollectedHnItem> fetchItem(Long hnId) {
            if (fetchedItemsByHnId.containsKey(hnId)) {
                return fetchedItemsByHnId.get(hnId);
            }
            if (!acquireQuota()) {
                return Optional.empty();
            }
            Optional<CollectedHnItem> item = hackerNewsClient
                    .findItem(context.url(), hnId)
                    .filter(HackerNewsCollector::isCollectable)
                    .map(HackerNewsCollector::toCollectedItem);
            fetchedItemsByHnId.put(hnId, item);
            return item;
        }

        private boolean acquireQuota() {
            QuotaDecision decision = quotaGuard.tryAcquire(context);
            if (!decision.allowed()) {
                quotaExhausted = true;
                log.info(
                        "Hacker News 호출 한도에 걸려 수집을 멈춘다: sourceId={}, {}, 풀리는 시각 {}",
                        context.sourceId(),
                        decision.status(),
                        decision.resetAt());
            }
            return decision.allowed();
        }

        void discard(List<CollectedHnItem> items) {
            skippedCount += items.size();
        }

        boolean isQuotaExhausted() {
            return quotaExhausted;
        }

        int getSkippedCount() {
            return skippedCount;
        }
    }
}
