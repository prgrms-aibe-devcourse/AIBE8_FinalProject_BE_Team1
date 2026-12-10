package com.readme.domain.techfeed.service;

import com.readme.domain.techfeed.dto.CollectedHnItem;
import com.readme.domain.techfeed.dto.HnItemSaveResult;
import com.readme.domain.techfeed.dto.RankedHnItem;
import com.readme.domain.techfeed.dto.response.HnItemResponse;
import com.readme.domain.techfeed.entity.HnItem;
import com.readme.domain.techfeed.mapper.HnItemMapper;
import com.readme.domain.techfeed.repository.HnItemRepository;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HnItemService {

    private static final int LATEST_ITEM_COUNT = 30;

    private final HnItemRepository hnItemRepository;
    private final HnItemMapper hnItemMapper;

    public List<HnItemResponse> getTopItems() {
        return hnItemRepository.findAllByTopRankIsNotNullOrderByTopRankAsc().stream()
                .map(hnItemMapper::toResponse)
                .toList();
    }

    public List<HnItemResponse> getLatestItems() {
        return hnItemRepository.findAllByOrderByPostedAtDesc(Limit.of(LATEST_ITEM_COUNT)).stream()
                .map(hnItemMapper::toResponse)
                .toList();
    }

    /**
     * 인기글은 받은 rank를 그대로 순위로 저장한다. 이미 저장된 hnId는 새로 저장하지 않고 순위만 바꾼다.
     */
    @Transactional
    public HnItemSaveResult createItems(List<RankedHnItem> topItems, List<CollectedHnItem> newItems) {
        // 인기글 요청만 실패해 빈 목록이 오면 지난 순위를 남겨 인기글 블록이 비지 않게 한다
        if (!topItems.isEmpty()) {
            hnItemRepository.updateAllTopRanksToNull(LocalDateTime.now());
        }
        Map<Long, Integer> topRanksByHnId = rankByHnId(topItems);
        Map<Long, CollectedHnItem> itemsByHnId = mergeByHnId(topItems, newItems);

        Set<Long> existingHnIds = updateExistingTopRanks(itemsByHnId.keySet(), topRanksByHnId);
        List<HnItem> savedItems = saveNewItems(itemsByHnId, existingHnIds, topRanksByHnId);

        int receivedCount = topItems.size() + newItems.size();
        return new HnItemSaveResult(savedItems.size(), receivedCount - savedItems.size());
    }

    /**
     * 화면에서 빠진 글을 지운다. 인기 순위가 없고 최신 목록(30개)에도 없는 글이다. (테크 피드 정책 POL-FEED-16)
     */
    @Transactional
    public int deleteHiddenItems() {
        List<Long> latestIds = hnItemRepository.findAllByOrderByPostedAtDesc(Limit.of(LATEST_ITEM_COUNT)).stream()
                .map(HnItem::getId)
                .toList();
        // 최신 목록이 비었다는 것은 저장된 글이 없다는 뜻이다. 빈 not in ()을 보내지 않는다
        if (latestIds.isEmpty()) {
            return 0;
        }
        return hnItemRepository.deleteAllByTopRankIsNullAndIdNotIn(latestIds);
    }

    private Map<Long, Integer> rankByHnId(List<RankedHnItem> topItems) {
        Map<Long, Integer> topRanksByHnId = new HashMap<>();
        topItems.forEach(ranked -> topRanksByHnId.putIfAbsent(ranked.item().hnId(), ranked.rank()));
        return topRanksByHnId;
    }

    private Map<Long, CollectedHnItem> mergeByHnId(List<RankedHnItem> topItems, List<CollectedHnItem> newItems) {
        Map<Long, CollectedHnItem> itemsByHnId = new LinkedHashMap<>();
        topItems.forEach(ranked -> itemsByHnId.putIfAbsent(ranked.item().hnId(), ranked.item()));
        newItems.forEach(item -> itemsByHnId.putIfAbsent(item.hnId(), item));
        return itemsByHnId;
    }

    private Set<Long> updateExistingTopRanks(Set<Long> hnIds, Map<Long, Integer> topRanksByHnId) {
        List<HnItem> existingItems = hnItemRepository.findAllByHnIdIn(hnIds);
        existingItems.stream()
                .filter(item -> topRanksByHnId.containsKey(item.getHnId()))
                .forEach(item -> item.updateTopRank(topRanksByHnId.get(item.getHnId())));
        return existingItems.stream().map(HnItem::getHnId).collect(Collectors.toSet());
    }

    private List<HnItem> saveNewItems(
            Map<Long, CollectedHnItem> itemsByHnId, Set<Long> existingHnIds, Map<Long, Integer> topRanksByHnId) {
        List<HnItem> newItems = itemsByHnId.values().stream()
                .filter(item -> !existingHnIds.contains(item.hnId()))
                .map(item -> new HnItem(
                        item.hnId(), item.title(), item.link(), item.postedAt(), topRanksByHnId.get(item.hnId())))
                .toList();
        return hnItemRepository.saveAll(newItems);
    }
}
