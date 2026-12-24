package grep.teum.domain.news.dto.newsdata;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsDataSkipReason;
import grep.teum.domain.news.enums.NewsDataStopReason;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NewsDataCategoryResultTest {

    @Test
    void 버린_기사를_중복과_제외로_나눠_센다() {
        NewsDataCategoryResult result = result(Map.of(
                NewsDataSkipReason.ALREADY_SAVED, 1,
                NewsDataSkipReason.RSS_SOURCE_DOMAIN, 2,
                NewsDataSkipReason.NO_SUMMARY, 4,
                NewsDataSkipReason.INVALID_LINK, 8,
                NewsDataSkipReason.INVALID_PUBLISHED_AT, 16,
                NewsDataSkipReason.INVALID_ARTICLE, 32));

        assertThat(result.duplicateCount()).isEqualTo(3);
        assertThat(result.skippedCount()).isEqualTo(60);
    }

    @Test
    void 버린_기사가_없으면_중복과_제외가_0이다() {
        NewsDataCategoryResult result = result(Map.of());

        assertThat(result.duplicateCount()).isZero();
        assertThat(result.skippedCount()).isZero();
    }

    private NewsDataCategoryResult result(Map<NewsDataSkipReason, Integer> skipped) {
        return new NewsDataCategoryResult(Category.AI, 1, 70, 7, NewsDataStopReason.NO_NEXT_PAGE, skipped);
    }
}
