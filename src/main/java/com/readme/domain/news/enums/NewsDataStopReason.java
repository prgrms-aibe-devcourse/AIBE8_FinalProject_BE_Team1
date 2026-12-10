package com.readme.domain.news.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NewsDataStopReason {
    CATEGORY_CREDIT_EXHAUSTED(false),
    RUN_CREDIT_EXHAUSTED(true),
    DAILY_CREDIT_EXHAUSTED(true),
    NO_NEXT_PAGE(false),
    REQUEST_FAILED(false),
    ACCESS_DENIED(true);

    private final boolean stopsRun;
}
