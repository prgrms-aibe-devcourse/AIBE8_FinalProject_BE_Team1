package grep.teum.domain.techfeed.dto.response;

import java.util.List;

public record MyTechFeedSubscriptionsResponse(int limit, List<SubscriptionItem> subscriptions) {

    public record SubscriptionItem(Long keywordId, String word, boolean userAdded) {}
}
