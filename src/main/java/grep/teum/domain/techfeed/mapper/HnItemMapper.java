package grep.teum.domain.techfeed.mapper;

import grep.teum.domain.techfeed.dto.response.HnItemResponse;
import grep.teum.domain.techfeed.entity.HnItem;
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
}
