package com.readme.domain.news.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NewsDataSkipReason {
    NO_SUMMARY(false),
    RSS_SOURCE_DOMAIN(true),
    INVALID_LINK(false),
    INVALID_PUBLISHED_AT(false);

    private final boolean duplicate;
}
