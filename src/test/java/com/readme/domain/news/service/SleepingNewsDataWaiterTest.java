package com.readme.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class SleepingNewsDataWaiterTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 9, 0);

    private final SleepingNewsDataWaiter waiter =
            new SleepingNewsDataWaiter(Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));

    @Test
    @Timeout(1)
    void 이미_지난_시각이면_바로_돌아온다() {
        waiter.waitUntil(NOW.minusMinutes(1));
        waiter.waitUntil(NOW);
    }

    @Test
    @Timeout(1)
    void 기다리다_인터럽트되면_인터럽트_상태를_복구하고_예외로_바꾼다() {
        Thread.currentThread().interrupt();

        assertThatThrownBy(() -> waiter.waitUntil(NOW.plusMinutes(15)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWSDATA_WAIT_INTERRUPTED_EXCEPTION);
        assertThat(Thread.interrupted()).isTrue();
    }
}
