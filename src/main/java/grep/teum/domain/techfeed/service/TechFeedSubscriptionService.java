package grep.teum.domain.techfeed.service;

import grep.teum.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import grep.teum.domain.keyword.entity.Keyword;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.techfeed.dto.HnItemCursor;
import grep.teum.domain.techfeed.dto.TechFeedSubscribeResult;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.techfeed.dto.response.TechFeedArticleResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedSubscribedBlockResponse;
import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.domain.techfeed.entity.TechFeedSubscription;
import grep.teum.domain.techfeed.mapper.HnItemMapper;
import grep.teum.domain.techfeed.repository.HnItemRepository;
import grep.teum.domain.techfeed.repository.HnItemTagRepository;
import grep.teum.domain.techfeed.repository.TechFeedSubscriptionRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TechFeedSubscriptionService {

    private static final int LIMIT = 10;
    private static final int BLOCK_SIZE = 5;
    private static final int PAGE_SIZE = 20;

    private final TechFeedSubscriptionRepository techFeedSubscriptionRepository;
    private final HnItemRepository hnItemRepository;
    private final HnItemTagRepository hnItemTagRepository;
    private final KeywordService keywordService;
    private final HnItemMapper hnItemMapper;

    /**
     * 키워드 파일에 있는 단어만 구독한다. 이미 구독했으면 그대로 성공으로 본다 (빠른 두 번 클릭).
     * 10개 한도는 저장 전에 개수를 세서 막는다. 거의 동시에 두 키워드를 구독하면 11개가 될 수 있지만 받아들인다 (#214).
     */
    @Transactional
    public TechFeedSubscribeResult subscribe(Long memberId, String word) {
        KeywordItem keyword = findKeyword(word);

        if (techFeedSubscriptionRepository.existsByMemberIdAndKeywordId(memberId, keyword.keywordId())) {
            return new TechFeedSubscribeResult(keyword.keywordId(), keyword.word(), false);
        }
        if (techFeedSubscriptionRepository.countByMemberId(memberId) >= LIMIT) {
            throw new BusinessException(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
        }
        techFeedSubscriptionRepository.save(new TechFeedSubscription(memberId, keyword.keywordId()));
        return new TechFeedSubscribeResult(keyword.keywordId(), keyword.word(), true);
    }

    @Transactional
    public void unsubscribe(Long memberId, Long keywordId) {
        techFeedSubscriptionRepository.deleteByMemberIdAndKeywordId(memberId, keywordId);
    }

    public MyTechFeedSubscriptionsResponse getMySubscriptions(Long memberId) {
        return new MyTechFeedSubscriptionsResponse(LIMIT, findSubscribedKeywords(memberId));
    }

    /**
     * 구독한 키워드마다 그 키워드가 붙은 글 전체 수와 최신 글 5개를 준다. 순서는 내 구독 목록과 같다.
     * 지금은 HN 글만 담는다. GeekNews 글은 GeekNews 키워드 태그가 생긴 뒤 합친다 (#246).
     */
    public List<TechFeedSubscribedBlockResponse> getSubscribedBlocks(Long memberId) {
        HnItemCursor first = HnItemCursor.first();
        return findSubscribedKeywords(memberId).stream()
                .map(keyword -> new TechFeedSubscribedBlockResponse(
                        keyword.keywordId(),
                        keyword.word(),
                        hnItemTagRepository.countByKeywordId(keyword.keywordId()),
                        findKeywordArticles(keyword.keywordId(), first, BLOCK_SIZE)))
                .toList();
    }

    /**
     * 구독한 키워드 하나가 붙은 글 전체를 최신순으로 20개씩 준다. 틀린 커서는 400, 구독하지 않은 키워드는 404다.
     */
    public CursorResponse<TechFeedArticleResponse> getKeywordArticles(Long memberId, Long keywordId, String cursor) {
        HnItemCursor current = HnItemCursor.decode(cursor);
        if (!techFeedSubscriptionRepository.existsByMemberIdAndKeywordId(memberId, keywordId)) {
            throw new BusinessException(ErrorCode.TECH_FEED_SUBSCRIPTION_NOT_FOUND_EXCEPTION);
        }
        // 다음 페이지가 있는지 알려고 하나 더 읽는다
        List<HnItem> items =
                hnItemRepository.findKeywordItems(keywordId, current.postedAt(), current.id(), Limit.of(PAGE_SIZE + 1));
        boolean hasNext = items.size() > PAGE_SIZE;
        List<HnItem> page = hasNext ? items.subList(0, PAGE_SIZE) : items;
        String nextCursor = hasNext ? HnItemCursor.from(page.getLast()).encode() : null;
        return CursorResponse.of(
                page.stream().map(hnItemMapper::toArticleResponse).toList(), nextCursor, hasNext);
    }

    private List<TechFeedArticleResponse> findKeywordArticles(Long keywordId, HnItemCursor cursor, int size) {
        return hnItemRepository.findKeywordItems(keywordId, cursor.postedAt(), cursor.id(), Limit.of(size)).stream()
                .map(hnItemMapper::toArticleResponse)
                .toList();
    }

    // 키워드 파일에서 빠진 키워드는 보이지 않는다
    private List<SubscriptionItem> findSubscribedKeywords(Long memberId) {
        Map<Long, String> wordsById = keywordFileItems().stream()
                .collect(Collectors.toMap(KeywordItem::keywordId, KeywordItem::word, (first, second) -> first));
        return findSubscriptions(memberId).stream()
                .map(TechFeedSubscription::getKeywordId)
                .filter(wordsById::containsKey)
                .map(keywordId -> new SubscriptionItem(keywordId, wordsById.get(keywordId)))
                .toList();
    }

    // 키워드는 keyword 도메인 데이터라 그 도메인 Service가 메모리에 올려 둔 키워드 파일에서 찾는다
    private KeywordItem findKeyword(String word) {
        String normalized = Keyword.normalize(word);
        return keywordFileItems().stream()
                .filter(item -> Keyword.normalize(item.word()).equals(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.KEYWORD_NOT_FOUND_EXCEPTION));
    }

    private List<KeywordItem> keywordFileItems() {
        return keywordService.getKeywordFile().stream()
                .flatMap(file -> file.keywords().stream())
                .toList();
    }

    private List<TechFeedSubscription> findSubscriptions(Long memberId) {
        return techFeedSubscriptionRepository.findAllByMemberIdOrderByIdAsc(memberId);
    }
}
