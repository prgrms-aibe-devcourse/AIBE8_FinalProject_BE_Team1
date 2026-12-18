package com.readme.domain.news.enums;

import com.readme.global.exception.ErrorCode;
import java.util.Optional;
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
    ACCESS_DENIED(true),
    REACHED_SAVED(false);

    private final boolean stopsRun;

    public static Optional<NewsDataStopReason> fromError(ErrorCode errorCode) {

        return switch (errorCode) {
            case NEWSDATA_RATE_LIMITED_EXCEPTION -> Optional.empty();
            case NEWSDATA_UNAUTHORIZED_EXCEPTION, NEWSDATA_FORBIDDEN_EXCEPTION -> Optional.of(ACCESS_DENIED);
            default -> Optional.of(REQUEST_FAILED);
        };
    }
}
