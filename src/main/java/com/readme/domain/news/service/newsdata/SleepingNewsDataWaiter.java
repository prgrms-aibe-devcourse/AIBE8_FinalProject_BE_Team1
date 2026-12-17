package com.readme.domain.news.service.newsdata;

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
        sleep(Duration.between(LocalDateTime.now(clock), resetAt), Map.of("resetAt", String.valueOf(resetAt)));
    }

    @Override
    public void waitFor(Duration duration) {
        sleep(duration, Map.of("duration", String.valueOf(duration)));
    }

    private void sleep(Duration duration, Map<String, String> errors) {
        if (duration.isNegative() || duration.isZero()) {
            return;
        }
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.NEWSDATA_WAIT_INTERRUPTED_EXCEPTION, errors);
        }
    }
}
