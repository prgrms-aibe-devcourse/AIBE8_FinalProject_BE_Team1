package com.readme.domain.keyword.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.keyword.dto.KeywordSeed;
import com.readme.domain.keyword.dto.response.MySubscriptionsResponse.SubscriptionItem;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.entity.Subscription;
import com.readme.domain.keyword.enums.KeywordType;
import com.readme.domain.news.enums.Category;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class KeywordMapperTest {

    private static final Long MEMBER_ID = 1L;

    private final KeywordMapper keywordMapper = Mappers.getMapper(KeywordMapper.class);

    @Test
    void 구독_목록을_구독한_키워드의_항목_목록으로_바꾼다() {
        Subscription claude = new Subscription(MEMBER_ID, keyword(11L, "클로드", Category.AI));
        Subscription kubernetes = new Subscription(MEMBER_ID, keyword(12L, "쿠버네티스", Category.DEV));

        List<SubscriptionItem> items = keywordMapper.toSubscriptionItemList(List.of(claude, kubernetes));

        assertThat(items)
                .containsExactly(
                        new SubscriptionItem(11L, "클로드", Category.AI, false),
                        new SubscriptionItem(12L, "쿠버네티스", Category.DEV, false));
    }

    @Test
    void 시드를_키워드로_바꾸면_생성자_규칙대로_표기와_정리된_값이_정해진다() {
        KeywordSeed seed = new KeywordSeed("  Spring Boot ", KeywordType.COLLECT, Category.DEV, List.of());

        Keyword keyword = keywordMapper.toKeyword(seed);

        assertThat(keyword.getDisplayWord()).isEqualTo("Spring Boot");
        assertThat(keyword.getNormalizedWord()).isEqualTo("springboot");
        assertThat(keyword.getType()).isEqualTo(KeywordType.COLLECT);
        assertThat(keyword.getCategory()).isEqualTo(Category.DEV);
    }

    @Test
    void 시드에_별칭이_있어도_키워드로_바꿀_때_별칭은_채우지_않는다() {
        KeywordSeed seed = new KeywordSeed("쿠버네티스", KeywordType.MATCH, Category.DEV, List.of("K8s", "Kube"));

        Keyword keyword = keywordMapper.toKeyword(seed);

        assertThat(keyword.getAliases()).isEmpty();
    }

    @Test
    void 기타_카테고리_시드를_키워드로_바꾸면_생성자가_예외를_던진다() {
        KeywordSeed seed = new KeywordSeed("testword", KeywordType.COLLECT, Category.ETC, List.of());

        assertThatThrownBy(() -> keywordMapper.toKeyword(seed))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.KEYWORD_CATEGORY_NOT_ALLOWED_EXCEPTION);
    }

    @Test
    void 회원_번호와_키워드로_구독을_만든다() {
        Keyword claude = keyword(11L, "클로드", Category.AI);

        Subscription subscription = keywordMapper.toSubscription(MEMBER_ID, claude);

        assertThat(subscription.getMemberId()).isEqualTo(MEMBER_ID);
        assertThat(subscription.getKeyword()).isSameAs(claude);
    }

    private Keyword keyword(Long id, String word, Category category) {
        Keyword keyword = new Keyword(word, KeywordType.MATCH, category);
        ReflectionTestUtils.setField(keyword, "id", id);
        return keyword;
    }
}
