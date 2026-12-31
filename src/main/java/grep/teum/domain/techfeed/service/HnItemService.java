package grep.teum.domain.techfeed.service;

import grep.teum.domain.keyword.service.KeywordMatcher;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.techfeed.dto.CollectedHnItem;
import grep.teum.domain.techfeed.dto.HnItemSaveResult;
import grep.teum.domain.techfeed.dto.HnTopRank;
import grep.teum.domain.techfeed.dto.response.HnItemResponse;
import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.domain.techfeed.entity.HnItemTag;
import grep.teum.domain.techfeed.mapper.HnItemMapper;
import grep.teum.domain.techfeed.repository.HnItemRepository;
import grep.teum.domain.techfeed.repository.HnItemTagRepository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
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

    private static final int LATEST_ITEM_COUNT = 50;

    private final HnItemRepository hnItemRepository;
    private final HnItemTagRepository hnItemTagRepository;
    private final KeywordService keywordService;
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

    // 수집기가 이미 저장한 글의 상세를 다시 부르지 않게 한다
    public Set<Long> findSavedHnIds(Collection<Long> hnIds) {
        if (hnIds.isEmpty()) {
            return Set.of();
        }
        return hnItemRepository.findAllByHnIdIn(hnIds).stream()
                .map(HnItem::getHnId)
                .collect(Collectors.toSet());
    }

    @Transactional
    public int tagSavedItems(Long keywordId) {
        KeywordMatcher matcher = keywordService.getMatcherOf(keywordId);
        List<HnItemTag> tags = hnItemRepository.findAll().stream()
                .filter(item -> matcher.matches(item.getTitle(), ""))
                .map(item -> new HnItemTag(item, keywordId))
                .toList();
        return hnItemTagRepository.saveAll(tags).size();
    }

    /**
     * 인기글은 받은 rank를 그대로 순위로 저장한다. 이미 저장된 글은 새로 저장하지 않고 순위만 바꾼다.
     * newItems는 수집기가 이번에 상세를 받은 새 글이다. 이미 저장된 hnId가 섞여 있으면 중복으로 센다.
     */
    @Transactional
    public HnItemSaveResult createItems(List<HnTopRank> topRanks, List<CollectedHnItem> newItems) {
        // 인기글 요청만 실패해 빈 목록이 오면 지난 순위를 남겨 인기글 블록이 비지 않게 한다
        if (!topRanks.isEmpty()) {
            hnItemRepository.updateAllTopRanksToNull(LocalDateTime.now());
        }
        Map<Long, Integer> topRanksByHnId = rankByHnId(topRanks);
        Map<Long, CollectedHnItem> itemsByHnId = firstByHnId(newItems);

        Set<Long> hnIds = new HashSet<>(topRanksByHnId.keySet());
        hnIds.addAll(itemsByHnId.keySet());
        Set<Long> existingHnIds = updateExistingTopRanks(hnIds, topRanksByHnId);
        List<HnItem> savedItems = saveNewItems(itemsByHnId, existingHnIds, topRanksByHnId);
        saveKeywordTags(savedItems);

        return new HnItemSaveResult(savedItems.size(), newItems.size() - savedItems.size());
    }

    /**
     * 화면에서 빠진 글을 지운다. 인기 순위가 없고 최신 목록(50개)에도 없는 글이다. (테크 피드 정책 POL-FEED-16)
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
        // 태그가 FK로 글을 가리키고 벌크 DELETE는 cascade가 돌지 않으므로 태그를 먼저 지운다
        hnItemTagRepository.deleteAllOfHiddenItems(latestIds);
        return hnItemRepository.deleteAllByTopRankIsNullAndIdNotIn(latestIds);
    }

    private Map<Long, Integer> rankByHnId(List<HnTopRank> topRanks) {
        Map<Long, Integer> topRanksByHnId = new HashMap<>();
        topRanks.forEach(topRank -> topRanksByHnId.putIfAbsent(topRank.hnId(), topRank.rank()));
        return topRanksByHnId;
    }

    private Map<Long, CollectedHnItem> firstByHnId(List<CollectedHnItem> items) {
        Map<Long, CollectedHnItem> itemsByHnId = new LinkedHashMap<>();
        items.forEach(item -> itemsByHnId.putIfAbsent(item.hnId(), item));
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

    private void saveKeywordTags(List<HnItem> items) {
        List<HnItemTag> tags = items.stream()
                .flatMap(item -> keywordService.match(item.getTitle(), "").keywordIds().stream()
                        .map(keywordId -> new HnItemTag(item, keywordId)))
                .toList();
        hnItemTagRepository.saveAll(tags);
    }
}
