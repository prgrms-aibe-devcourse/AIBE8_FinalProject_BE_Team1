package com.readme.domain.news.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NewsDataSkipReason {
    NO_SUMMARY(false),
    RSS_SOURCE_DOMAIN(true),
    INVALID_LINK(false),
    INVALID_PUBLISHED_AT(false),
    ALREADY_SAVED(true),
    INVALID_ARTICLE(false),
    SAME_LINK(true);

    private final boolean duplicate;
}
