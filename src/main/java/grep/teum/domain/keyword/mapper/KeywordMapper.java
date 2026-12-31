package grep.teum.domain.keyword.mapper;

import grep.teum.domain.keyword.dto.KeywordSeed;
import grep.teum.domain.keyword.dto.SubscribeResult;
import grep.teum.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import grep.teum.domain.keyword.dto.response.MySubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.keyword.entity.Keyword;
import grep.teum.domain.keyword.entity.Subscription;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface KeywordMapper {

    @Mapping(target = "keywordId", source = "keyword.id")
    @Mapping(target = "word", source = "keyword.displayWord")
    @Mapping(target = "category", source = "keyword.category")
    @Mapping(target = "userAdded", source = "keyword.userAdded")
    SubscriptionItem toSubscriptionItem(Subscription subscription);

    List<SubscriptionItem> toSubscriptionItemList(List<Subscription> subscriptions);

    @Mapping(target = "keywordId", source = "id")
    @Mapping(target = "word", source = "displayWord")
    KeywordItem toKeywordItem(Keyword keyword);

    @Mapping(target = "keywordId", source = "keyword.id")
    @Mapping(target = "word", source = "keyword.displayWord")
    SubscribeResult toSubscribeResult(Keyword keyword, boolean created);

    @Mapping(target = "aliases", ignore = true)
    Keyword toKeyword(KeywordSeed seed);

    @Mapping(target = "memberId", source = "memberId")
    @Mapping(target = "keyword", source = "keyword")
    Subscription toSubscription(Long memberId, Keyword keyword);
}
