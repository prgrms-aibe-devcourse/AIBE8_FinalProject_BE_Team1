package com.readme.domain.keyword.service;

import com.readme.domain.keyword.dto.SubscribeResult;
import com.readme.domain.keyword.dto.response.MySubscriptionsResponse;
import com.readme.domain.keyword.dto.response.MySubscriptionsResponse.SubscriptionItem;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.entity.Subscription;
import com.readme.domain.keyword.entity.SubscriptionCount;
import com.readme.domain.keyword.mapper.KeywordMapper;
import com.readme.domain.keyword.repository.KeywordRepository;
import com.readme.domain.keyword.repository.SubscriptionCountRepository;
import com.readme.domain.keyword.repository.SubscriptionRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubscriptionService {

    private static final int LIMIT = 10;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionCountRepository subscriptionCountRepository;
    private final KeywordRepository keywordRepository;
    private final TransactionTemplate transactionTemplate;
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

        subscriptionRepository.save(new Subscription(memberId, keyword));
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
}
