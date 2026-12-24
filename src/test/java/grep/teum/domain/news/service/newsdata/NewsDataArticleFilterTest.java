package grep.teum.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.news.dto.newsdata.NewsDataArticle;
import grep.teum.domain.news.enums.NewsDataSkipReason;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class NewsDataArticleFilterTest {

    private static final String VALID_PUBLISHED_AT = "2026-12-09T00:00:00Z";

    private final NewsDataArticleFilter filter = new NewsDataArticleFilter();

    @Test
    void 요약_링크_발행_시각이_모두_맞으면_통과한다() {
        assertThat(filter.check(article("https://example.com/1", VALID_PUBLISHED_AT)))
                .isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"2026-12-09 00:00:00", "어제", "2026-12-09T09:00:00+09:00"})
    void 발행_시각이_없거나_형식이_틀리거나_UTC가_아니면_발행_시각_오류다(String publishedAt) {
        assertThat(filter.check(article("https://example.com/1", publishedAt)))
                .contains(NewsDataSkipReason.INVALID_PUBLISHED_AT);
    }

    @Test
    void RSS_언론사_도메인이면_발행_시각이_틀려도_RSS_출처_도메인으로_거른다() {
        assertThat(filter.check(article("https://www.etoday.co.kr/news/1", "2026-12-09T09:00:00+09:00")))
                .contains(NewsDataSkipReason.RSS_SOURCE_DOMAIN);
    }

    private NewsDataArticle article(String url, String publishedAt) {
        return new NewsDataArticle("id", "제목", url, "요약", publishedAt, "korean", List.of(), false, null);
    }
}
