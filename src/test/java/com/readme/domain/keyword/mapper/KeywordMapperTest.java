package com.readme.domain.keyword.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.keyword.dto.response.MySubscriptionsResponse.SubscriptionItem;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.entity.Subscription;
import com.readme.domain.keyword.enums.KeywordType;
import com.readme.domain.news.enums.Category;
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

    private Keyword keyword(Long id, String word, Category category) {
        Keyword keyword = new Keyword(word, KeywordType.MATCH, category);
        ReflectionTestUtils.setField(keyword, "id", id);
        return keyword;
    }
}
