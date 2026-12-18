package com.readme.domain.techfeed.service;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.api.ApiCollector;
import com.readme.domain.collect.api.QuotaDecision;
import com.readme.domain.collect.api.QuotaGuard;
import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.techfeed.dto.CollectedHnItem;
import com.readme.domain.techfeed.dto.HnApiItem;
import com.readme.domain.techfeed.dto.HnItemSaveResult;
import com.readme.domain.techfeed.dto.HnTopRank;
import com.readme.global.exception.BusinessException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Hacker News 인기글 30개와 최신글 50개를 받아 hn_item에 저장한다.
 * 이미 저장한 글은 상세를 다시 부르지 않고 인기 순위만 바꾼다. 새 번호만 상세를 부른다.
 * 호출 한도에 걸리면 예외 없이 받은 만큼만 저장하고 끝낸다 (#63: 한도는 오류가 아니라 예상한 상황).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HackerNewsCollector implements ApiCollector {

    private static final String COLLECTOR_KEY = "HACKER_NEWS";
    private static final int TOP_ITEM_COUNT = 30;
    private static final int NEW_ITEM_COUNT = 50;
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
        List<HnTopRank> topRanks = run.fetchList(hackerNewsClient::getTopStoryIds, TOP_ITEM_COUNT);
        // 인기글을 다 받지 못했으면 빈 목록으로 넘겨 지난 순위를 그대로 둔다 (HnItemService.createItems)
        if (run.isQuotaExhausted()) {
            run.discard(topRanks);
            topRanks = List.of();
        }
        run.fetchList(hackerNewsClient::getNewStoryIds, NEW_ITEM_COUNT);

        HnItemSaveResult saveResult = hnItemService.createItems(topRanks, run.getNewItems());
        int duplicateCount = run.getDuplicateCount() + saveResult.duplicateCount();
        return new CollectResult(saveResult.savedCount(), duplicateCount, run.getSkippedCount());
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
     * 수집 한 번의 상태. 이미 저장한 글과 두 목록에 모두 있는 글은 상세를 다시 부르지 않고, 한도에 걸리면 그 뒤로는 부르지 않는다.
     * 글 하나의 상세 요청이 실패하면 그 글만 건너뛴다. 번호 목록 요청이 실패하면 수집 실패로 올린다 (테크 피드 정책 「예외와 경계값」).
     */
    private class CollectRun {

        private final ApiCollectContext context;
        private final Map<Long, Optional<CollectedHnItem>> fetchedItemsByHnId = new LinkedHashMap<>();
        private boolean quotaExhausted;
        private int duplicateCount;
        private int skippedCount;

        CollectRun(ApiCollectContext context) {
            this.context = context;
        }

        // 저장하지 않는 글은 빠지기만 하고, 남은 글은 목록에서의 원래 자리를 rank로 갖는다
        List<HnTopRank> fetchList(Function<String, List<Long>> storyIdsRequest, int itemCount) {
            if (quotaExhausted || !acquireQuota()) {
                return List.of();
            }
            List<Long> hnIds = storyIdsRequest.apply(context.url()).stream()
                    .limit(itemCount)
                    .toList();
            Set<Long> savedHnIds = hnItemService.findSavedHnIds(hnIds);
            List<HnTopRank> topRanks = new ArrayList<>();
            for (int index = 0; index < hnIds.size(); index++) {
                Long hnId = hnIds.get(index);
                boolean kept = isKept(hnId, savedHnIds);
                if (quotaExhausted) {
                    break;
                }
                if (kept) {
                    topRanks.add(new HnTopRank(hnId, index + 1));
                }
            }
            return topRanks;
        }

        // 이미 저장한 글과 이번 수집에서 이미 받은 글은 중복으로 센다
        private boolean isKept(Long hnId, Set<Long> savedHnIds) {
            if (savedHnIds.contains(hnId)) {
                duplicateCount++;
                return true;
            }
            boolean alreadyFetched = fetchedItemsByHnId.containsKey(hnId);
            Optional<CollectedHnItem> item = fetchItem(hnId);
            if (quotaExhausted) {
                return false;
            }
            if (item.isEmpty()) {
                skippedCount++;
                return false;
            }
            if (alreadyFetched) {
                duplicateCount++;
            }
            return true;
        }

        private Optional<CollectedHnItem> fetchItem(Long hnId) {
            if (fetchedItemsByHnId.containsKey(hnId)) {
                return fetchedItemsByHnId.get(hnId);
            }
            if (!acquireQuota()) {
                return Optional.empty();
            }
            Optional<CollectedHnItem> item = requestItem(hnId)
                    .filter(HackerNewsCollector::isCollectable)
                    .map(HackerNewsCollector::toCollectedItem);
            fetchedItemsByHnId.put(hnId, item);
            return item;
        }

        // 실패 원인은 HackerNewsClient가 로그로 남긴다
        private Optional<HnApiItem> requestItem(Long hnId) {
            try {
                return hackerNewsClient.findItem(context.url(), hnId);
            } catch (BusinessException e) {
                return Optional.empty();
            }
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

        // 인기글 도중 한도에 걸리면 최신글은 부르지 않으므로, 지금까지 받은 것은 모두 인기글 몫이다
        void discard(List<HnTopRank> topRanks) {
            skippedCount += topRanks.size();
            duplicateCount = 0;
            fetchedItemsByHnId.clear();
        }

        List<CollectedHnItem> getNewItems() {
            return fetchedItemsByHnId.values().stream()
                    .flatMap(Optional::stream)
                    .toList();
        }

        int getDuplicateCount() {
            return duplicateCount;
        }

        boolean isQuotaExhausted() {
            return quotaExhausted;
        }

        int getSkippedCount() {
            return skippedCount;
        }
    }
}
