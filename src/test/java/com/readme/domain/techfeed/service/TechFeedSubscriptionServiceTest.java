package com.readme.domain.techfeed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import com.readme.domain.keyword.service.KeywordService;
import com.readme.domain.techfeed.dto.TechFeedSubscribeResult;
import com.readme.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse.SubscriptionItem;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class TechFeedSubscriptionServiceTest {

    private static final Long MEMBER_ID = 990_301L;
    private static final int LIMIT = 10;

    @Autowired
    private TechFeedSubscriptionService techFeedSubscriptionService;

    @Autowired
    private KeywordService keywordService;

    private List<KeywordItem> keywords;

    @BeforeEach
    void setUp() {
        keywords = keywordService.getKeywordFile().stream()
                .flatMap(file -> file.keywords().stream())
                .toList();
        assertThat(keywords).hasSizeGreaterThan(LIMIT);
    }

    @Test
    void 새로_구독하면_created가_true_이미_구독했으면_false다() {
        KeywordItem keyword = keywords.getFirst();

        TechFeedSubscribeResult first = techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word());
        TechFeedSubscribeResult second = techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word());

        assertThat(first.created()).isTrue();
        assertThat(first.keywordId()).isEqualTo(keyword.keywordId());
        assertThat(second.created()).isFalse();
        assertThat(techFeedSubscriptionService.getMySubscriptions(MEMBER_ID).subscriptions())
                .hasSize(1);
    }

    @Test
    void 단어_앞뒤_공백은_무시하고_찾는다() {
        KeywordItem keyword = keywords.getFirst();

        TechFeedSubscribeResult result = techFeedSubscriptionService.subscribe(MEMBER_ID, "  " + keyword.word() + " ");

        assertThat(result.keywordId()).isEqualTo(keyword.keywordId());
        assertThat(result.word()).isEqualTo(keyword.word());
    }

    @Test
    void 키워드_파일에_없는_단어는_구독할_수_없다() {
        assertThatThrownBy(() -> techFeedSubscriptionService.subscribe(MEMBER_ID, "없는키워드zz"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.KEYWORD_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 열한번째_구독은_거절하고_이미_구독한_키워드는_10개여도_성공이다() {
        keywords.subList(0, LIMIT).forEach(keyword -> techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word()));

        assertThatThrownBy(() -> techFeedSubscriptionService.subscribe(
                        MEMBER_ID, keywords.get(LIMIT).word()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
        assertThat(techFeedSubscriptionService
                        .subscribe(MEMBER_ID, keywords.getFirst().word())
                        .created())
                .isFalse();
    }

    @Test
    void 목록은_구독한_순서대로_한도와_함께_준다() {
        techFeedSubscriptionService.subscribe(MEMBER_ID, keywords.get(2).word());
        techFeedSubscriptionService.subscribe(MEMBER_ID, keywords.get(0).word());

        var response = techFeedSubscriptionService.getMySubscriptions(MEMBER_ID);

        assertThat(response.limit()).isEqualTo(LIMIT);
        assertThat(response.subscriptions())
                .extracting(SubscriptionItem::keywordId)
                .containsExactly(keywords.get(2).keywordId(), keywords.get(0).keywordId());
    }

    @Test
    void 해제하면_목록에서_빠지고_구독하지_않은_키워드를_해제해도_예외가_없다() {
        KeywordItem keyword = keywords.getFirst();
        techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word());

        techFeedSubscriptionService.unsubscribe(MEMBER_ID, keyword.keywordId());
        techFeedSubscriptionService.unsubscribe(MEMBER_ID, keyword.keywordId());

        assertThat(techFeedSubscriptionService.getMySubscriptions(MEMBER_ID).subscriptions())
                .isEmpty();
    }
}
