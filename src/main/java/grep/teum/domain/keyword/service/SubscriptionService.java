package grep.teum.domain.keyword.service;

import grep.teum.domain.keyword.dto.SubscribeResult;
import grep.teum.domain.keyword.dto.response.MySubscriptionsResponse;
import grep.teum.domain.keyword.dto.response.MySubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.keyword.entity.Keyword;
import grep.teum.domain.keyword.entity.SubscriptionCount;
import grep.teum.domain.keyword.mapper.KeywordMapper;
import grep.teum.domain.keyword.repository.KeywordRepository;
import grep.teum.domain.keyword.repository.SubscriptionCountRepository;
import grep.teum.domain.keyword.repository.SubscriptionRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubscriptionService {

    private static final int LIMIT = 10;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionCountRepository subscriptionCountRepository;
    private final KeywordRepository keywordRepository;
    private final KeywordMapper keywordMapper;

    @Transactional
    public SubscribeResult subscribe(Long memberId, String word) {
        subscriptionCountRepository.createIfAbsent(memberId, LocalDateTime.now(SEOUL));
        SubscriptionCount count =
                subscriptionCountRepository.findByMemberIdForUpdate(memberId).orElseThrow();

        Keyword keyword = keywordRepository
                .findByWord(Keyword.normalize(word))
                .orElseThrow(() -> new BusinessException(ErrorCode.KEYWORD_NOT_FOUND_EXCEPTION));

        if (subscriptionRepository.existsByMemberIdAndKeywordId(memberId, keyword.getId())) {
            return keywordMapper.toSubscribeResult(keyword, false);
        }

        if (count.isFull(LIMIT)) {
            throw new BusinessException(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
        }

        subscriptionRepository.save(keywordMapper.toSubscription(memberId, keyword));
        count.increaseSubscribedCount();
        return keywordMapper.toSubscribeResult(keyword, true);
    }

    @Transactional
    public void unsubscribe(Long memberId, Long keywordId) {
        int deleted = subscriptionRepository.deleteByMemberIdAndKeywordId(memberId, keywordId);
        if (deleted == 1) {
            subscriptionCountRepository.decrease(memberId, LocalDateTime.now(SEOUL));
        }
    }

    public MySubscriptionsResponse getMySubscriptions(Long memberId) {
        List<SubscriptionItem> subscriptions =
                keywordMapper.toSubscriptionItemList(subscriptionRepository.findAllByMemberIdOrderByIdAsc(memberId));
        return new MySubscriptionsResponse(LIMIT, subscriptions);
    }

    public List<Long> findSubscribedKeywordIds(Long memberId) {
        return subscriptionRepository.findAllByMemberIdOrderByIdAsc(memberId).stream()
                .map(subscription -> subscription.getKeyword().getId())
                .toList();
    }

    public boolean isSubscribed(Long memberId, Long keywordId) {
        return subscriptionRepository.existsByMemberIdAndKeywordId(memberId, keywordId);
    }
}
