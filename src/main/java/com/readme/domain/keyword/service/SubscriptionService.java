package com.readme.domain.keyword.service;

import com.readme.domain.keyword.dto.SubscribeResult;
import com.readme.domain.keyword.dto.response.MySubscriptionsResponse;
import com.readme.domain.keyword.dto.response.MySubscriptionsResponse.SubscriptionItem;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.entity.Subscription;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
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

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SubscribeResult subscribe(Long memberId, String word) {
        Keyword keyword = keywordRepository
                .findByWord(Keyword.normalize(word))
                .orElseThrow(() -> new BusinessException(ErrorCode.KEYWORD_NOT_FOUND_EXCEPTION));

        if (subscriptionRepository.existsByMemberIdAndKeywordId(memberId, keyword.getId())) {
            return keywordMapper.toSubscribeResult(keyword, false);
        }

        try {
            transactionTemplate.executeWithoutResult(status -> {
                LocalDateTime now = LocalDateTime.now(SEOUL);
                subscriptionCountRepository.createIfAbsent(memberId, now);

                if (subscriptionCountRepository.increaseIfUnderLimit(memberId, LIMIT, now) == 0) {
                    throw new BusinessException(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
                }
                subscriptionRepository.saveAndFlush(new Subscription(memberId, keyword));
            });
            return keywordMapper.toSubscribeResult(keyword, true);
        } catch (DataIntegrityViolationException e) {
            if (subscriptionRepository.existsByMemberIdAndKeywordId(memberId, keyword.getId())) {
                return keywordMapper.toSubscribeResult(keyword, false);
            }
            throw e;
        }
    }

    @Transactional
    public void unsubscribe(Long memberId, Long keywordId) {
        int deleted = subscriptionRepository.deleteByMemberIdAndKeywordId(memberId, keywordId);
        if (deleted == 1) {
            subscriptionCountRepository.decrease(memberId, LocalDateTime.now(SEOUL));
        }
    }

    public MySubscriptionsResponse getMySubscriptions(Long memberId) {
        List<SubscriptionItem> subscriptions = subscriptionRepository.findAllByMemberIdOrderByIdAsc(memberId).stream()
                .map(subscription -> keywordMapper.toSubscriptionItem(subscription.getKeyword()))
                .toList();
        return new MySubscriptionsResponse(LIMIT, subscriptions);
    }
}
