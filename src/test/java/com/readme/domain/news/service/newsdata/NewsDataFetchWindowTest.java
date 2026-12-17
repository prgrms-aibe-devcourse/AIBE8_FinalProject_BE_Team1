package com.readme.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NewsDataFetchWindowTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 18, 0);

    private final NewsDataFetchWindow fetchWindow =
            new NewsDataFetchWindow(Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));

    @Test
    void 지난_성공_시작이_오늘_06시면_어제_17시부터_받는다() {
        LocalDateTime lastSuccessStartedAt = LocalDateTime.of(2026, 12, 10, 6, 0);

        assertThat(fetchWindow.fromDate(Optional.of(lastSuccessStartedAt)))
                .isEqualTo(LocalDateTime.of(2026, 12, 9, 17, 0));
    }

    @Test
    void 지난_성공이_없으면_지금부터_24시간_전부터_받는다() {
        assertThat(fetchWindow.fromDate(Optional.empty())).isEqualTo(LocalDateTime.of(2026, 12, 9, 18, 0));
    }
}
