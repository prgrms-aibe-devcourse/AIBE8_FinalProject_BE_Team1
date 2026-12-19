package grep.teum.domain.keyword.dto.response;

import grep.teum.domain.news.enums.Category;
import java.util.List;

public record MySubscriptionsResponse(int limit, List<SubscriptionItem> subscriptions) {

    public record SubscriptionItem(Long keywordId, String word, Category category, boolean userAdded) {}
}
