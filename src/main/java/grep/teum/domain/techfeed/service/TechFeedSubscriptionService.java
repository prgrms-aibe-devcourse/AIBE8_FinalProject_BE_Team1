package grep.teum.domain.techfeed.service;

import grep.teum.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import grep.teum.domain.keyword.entity.Keyword;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.techfeed.dto.TechFeedSubscribeResult;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.techfeed.dto.response.TechFeedArticleResponse;
import grep.teum.domain.techfeed.entity.TechFeedSubscription;
import grep.teum.domain.techfeed.mapper.HnItemMapper;
import grep.teum.domain.techfeed.repository.HnItemRepository;
import grep.teum.domain.techfeed.repository.TechFeedSubscriptionRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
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
    private static final int MAX_ARTICLES = 200;

    private final TechFeedSubscriptionRepository techFeedSubscriptionRepository;
    private final HnItemRepository hnItemRepository;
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
        Map<Long, String> wordsById = keywordFileItems().stream()
                .collect(Collectors.toMap(KeywordItem::keywordId, KeywordItem::word, (first, second) -> first));
        // 키워드 파일에서 빠진 키워드는 목록에 보이지 않는다
        List<SubscriptionItem> subscriptions = findSubscriptions(memberId).stream()
                .map(TechFeedSubscription::getKeywordId)
                .filter(wordsById::containsKey)
                .map(keywordId -> new SubscriptionItem(keywordId, wordsById.get(keywordId)))
                .toList();
        return new MyTechFeedSubscriptionsResponse(LIMIT, subscriptions);
    }

    /**
     * 구독 키워드 중 하나라도 붙은 글을 작성 시각 최신순으로 한 목록에 담아 준다. 커서 없이 최대 200개다.
     * 지금은 HN 글만 담는다. GeekNews 글은 GeekNews 키워드 태그가 생긴 뒤 같은 목록에 합친다 (#246).
     */
    public List<TechFeedArticleResponse> getSubscribedArticles(Long memberId) {
        List<Long> keywordIds = findSubscriptions(memberId).stream()
                .map(TechFeedSubscription::getKeywordId)
                .toList();
        // 구독이 없으면 빈 in ()을 보내지 않는다
        if (keywordIds.isEmpty()) {
            return List.of();
        }
        return hnItemRepository.findSubscribedItems(keywordIds, Limit.of(MAX_ARTICLES)).stream()
                .map(hnItemMapper::toArticleResponse)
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
