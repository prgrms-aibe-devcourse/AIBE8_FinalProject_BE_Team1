package grep.teum.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import grep.teum.domain.collect.service.CollectLogService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NewsDataFetchWindowTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 18, 0);

    private final CollectLogService collectLogService = mock(CollectLogService.class);
    private final NewsDataFetchWindow fetchWindow = new NewsDataFetchWindow(
            collectLogService, Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));

    @Test
    void 지난_성공_시작이_오늘_06시면_13시간_전인_어제_17시부터_받는다() {
        given(collectLogService.findLastSuccessStartedAt("NEWSDATA"))
                .willReturn(Optional.of(LocalDateTime.of(2026, 12, 10, 6, 0)));

        assertThat(fetchWindow.fromDate()).isEqualTo(LocalDateTime.of(2026, 12, 9, 17, 0));
    }

    @Test
    void 지난_성공이_없으면_지금부터_24시간_전부터_받는다() {
        given(collectLogService.findLastSuccessStartedAt("NEWSDATA")).willReturn(Optional.empty());

        assertThat(fetchWindow.fromDate()).isEqualTo(LocalDateTime.of(2026, 12, 9, 18, 0));
    }

    @Test
    void 마지막_성공_시각은_NEWSDATA_수집기_키로_찾는다() {
        given(collectLogService.findLastSuccessStartedAt(anyString())).willReturn(Optional.empty());

        fetchWindow.fromDate();

        verify(collectLogService).findLastSuccessStartedAt("NEWSDATA");
    }
}
