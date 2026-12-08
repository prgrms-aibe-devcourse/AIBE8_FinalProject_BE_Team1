package com.readme.domain.techfeed.dto;

import java.time.LocalDateTime;

public record HnItemResponse(
        Long hnId, String title, String link, String discussionLink, LocalDateTime postedAt, Integer topRank) {}
