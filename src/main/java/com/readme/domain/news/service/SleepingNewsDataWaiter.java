package com.readme.domain.news.service;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SleepingNewsDataWaiter implements NewsDataWaiter {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final Clock clock;

    public SleepingNewsDataWaiter() {
        this(Clock.system(SEOUL));
    }

    SleepingNewsDataWaiter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void waitUntil(LocalDateTime resetAt) {
        Duration remaining = Duration.between(LocalDateTime.now(clock), resetAt);
        if (remaining.isNegative() || remaining.isZero()) {
            return;
        }
        try {
            Thread.sleep(remaining);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(
                    ErrorCode.NEWSDATA_WAIT_INTERRUPTED_EXCEPTION, Map.of("resetAt", String.valueOf(resetAt)));
        }
    }
}
