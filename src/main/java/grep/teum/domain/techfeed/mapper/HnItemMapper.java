package grep.teum.domain.techfeed.mapper;

import grep.teum.domain.techfeed.dto.response.HnItemResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedArticleResponse;
import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.domain.techfeed.enums.TechFeedSource;
import org.springframework.stereotype.Component;

@Component
public class HnItemMapper {

    public HnItemResponse toResponse(HnItem hnItem) {
        return new HnItemResponse(
                hnItem.getHnId(),
                hnItem.getTitle(),
                hnItem.getLink(),
                hnItem.getDiscussionLink(),
                hnItem.getPostedAt(),
                hnItem.getTopRank());
    }

    public TechFeedArticleResponse toArticleResponse(HnItem hnItem) {
        return new TechFeedArticleResponse(
                TechFeedSource.HACKER_NEWS.getLabel(),
                hnItem.getId(),
                hnItem.getTitle(),
                null,
                hnItem.getLink(),
                hnItem.getDiscussionLink(),
                hnItem.getPostedAt());
    }
}
