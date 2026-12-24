package grep.teum.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.news.dto.newsdata.NewsDataCategoryResult;
import grep.teum.domain.news.dto.response.NewsDataCollectDetailResponse;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsDataSkipReason;
import grep.teum.domain.news.enums.NewsDataStopReason;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class NewsDataCollectDetailServiceTest {

    private static final long COLLECT_LOG_ID = 990_355_000L;
    private static final NewsDataCategoryResult RESULT = new NewsDataCategoryResult(
            Category.SECURITY,
            7,
            30,
            21,
            NewsDataStopReason.CATEGORY_CREDIT_EXHAUSTED,
            Map.of(
                    NewsDataSkipReason.ALREADY_SAVED, 2,
                    NewsDataSkipReason.RSS_SOURCE_DOMAIN, 3,
                    NewsDataSkipReason.NO_SUMMARY, 4));

    @Autowired
    private NewsDataCollectDetailService newsDataCollectDetailService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 카테고리_결과를_한_줄로_저장한다() {
        newsDataCollectDetailService.record(COLLECT_LOG_ID, RESULT);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM newsdata_collect_detail WHERE collect_log_id = ?", COLLECT_LOG_ID);
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst())
                .containsEntry("category", "SECURITY")
                .containsEntry("fetched_count", 30)
                .containsEntry("saved_count", 21)
                .containsEntry("duplicate_count", 5)
                .containsEntry("skipped_count", 4)
                .containsEntry("used_credits", 7)
                .containsEntry("stop_reason", "CATEGORY_CREDIT_EXHAUSTED");
        assertThat(rows.getFirst().get("created_at")).isNotNull();
        assertThat(rows.getFirst().get("updated_at")).isNotNull();
    }

    @Test
    void 최신순으로_50건까지만_준다() {
        for (int i = 1; i <= 51; i++) {
            newsDataCollectDetailService.record(COLLECT_LOG_ID + i, RESULT);
        }

        List<NewsDataCollectDetailResponse> details = newsDataCollectDetailService.getRecentDetails();

        List<Long> newestFirst = LongStream.rangeClosed(0, 49)
                .mapToObj(i -> COLLECT_LOG_ID + 51 - i)
                .toList();
        assertThat(details)
                .extracting(NewsDataCollectDetailResponse::collectLogId)
                .containsExactlyElementsOf(newestFirst);
    }
}
