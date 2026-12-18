package com.readme.domain.techfeed.mapper;

import com.readme.domain.techfeed.dto.response.HnItemResponse;
import com.readme.domain.techfeed.entity.HnItem;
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
