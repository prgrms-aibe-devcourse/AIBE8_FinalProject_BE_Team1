package grep.teum.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.collect.rss.SummaryCleaner;
import grep.teum.domain.news.dto.newsdata.NewsDataArticle;
import grep.teum.domain.news.enums.NewsDataSkipReason;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NewsDataArticleCleanerTest {

    private final NewsDataArticleCleaner cleaner = new NewsDataArticleCleaner();
    private final NewsDataArticleFilter filter = new NewsDataArticleFilter();

    @Test
    void 제목의_태그를_지운다() {
        assertThat(cleaner.cleanTitle("<b>삼성전자</b> 실적 <em>발표</em>")).isEqualTo("삼성전자 실적 발표");
    }

    @Test
    void 제목의_HTML_엔티티를_원래_문자로_바꾼다() {
        assertThat(cleaner.cleanTitle("AT&amp;T, &quot;5G&quot; &lt;속보&gt;")).isEqualTo("AT&T, \"5G\" <속보>");
    }

    @Test
    void 제목의_앞뒤_공백을_정리한다() {
        assertThat(cleaner.cleanTitle("  삼성전자 실적 발표 \n")).isEqualTo("삼성전자 실적 발표");
    }

    @Test
    void 태그_없는_평문_제목은_그대로다() {
        assertThat(cleaner.cleanTitle("삼성전자 실적 발표")).isEqualTo("삼성전자 실적 발표");
    }

    @Test
    void 제목이_null이면_null이다() {
        assertThat(cleaner.cleanTitle(null)).isNull();
    }

    @Test
    void 태그만_있는_요약은_정리하면_null이라_거르기에서_요약_없음으로_빠진다() {
        NewsDataArticle raw = article("<b>제목</b>", "<p></p>");

        NewsDataArticle cleaned =
                article(cleaner.cleanTitle(raw.title()), SummaryCleaner.clean(raw.metaDescription(), null));

        assertThat(cleaned.metaDescription()).isNull();
        assertThat(filter.check(cleaned)).contains(NewsDataSkipReason.NO_SUMMARY);
        assertThat(filter.check(raw)).isEqualTo(Optional.empty());
    }

    @Test
    void 엔티티가_든_요약은_정리하면_원래_문자로_바뀌고_거르기를_통과한다() {
        NewsDataArticle raw = article("AT&amp;T 실적", "<p>AT&amp;T가 &quot;5G&quot; 실적을 냈다</p>");

        NewsDataArticle cleaned =
                article(cleaner.cleanTitle(raw.title()), SummaryCleaner.clean(raw.metaDescription(), null));

        assertThat(cleaned.title()).isEqualTo("AT&T 실적");
        assertThat(cleaned.metaDescription()).isEqualTo("AT&T가 \"5G\" 실적을 냈다");
        assertThat(filter.check(cleaned)).isEmpty();
    }

    @Test
    void 기사의_제목과_요약을_둘_다_정리한다() {
        NewsDataArticle cleaned =
                cleaner.clean(fullArticle("<b>AT&amp;T</b> 실적", "<p>AT&amp;T가 &quot;5G&quot; 실적을 냈다</p>"));

        assertThat(cleaned.title()).isEqualTo("AT&T 실적");
        assertThat(cleaned.metaDescription()).isEqualTo("AT&T가 \"5G\" 실적을 냈다");
    }

    @Test
    void 제목과_요약_말고_다른_필드는_그대로다() {
        NewsDataArticle raw = fullArticle("<b>제목</b>", "<p>요약</p>");

        NewsDataArticle cleaned = cleaner.clean(raw);

        assertThat(cleaned)
                .usingRecursiveComparison()
                .ignoringFields("title", "metaDescription")
                .isEqualTo(raw);
        assertThat(cleaned.url()).isEqualTo("https://example.com/view?id=1&utm_source=newsdata");
        assertThat(cleaned.source()).isSameAs(raw.source());
        assertThat(cleaned.category()).isSameAs(raw.category());
    }

    @Test
    void 요약이_태그뿐이면_정리한_기사의_요약은_null이다() {
        NewsDataArticle cleaned = cleaner.clean(fullArticle("제목", "<p></p>"));

        assertThat(cleaned.metaDescription()).isNull();
        assertThat(cleaned.title()).isEqualTo("제목");
    }

    private NewsDataArticle fullArticle(String title, String metaDescription) {
        return new NewsDataArticle(
                "0123456789abcdef",
                title,
                "https://example.com/view?id=1&utm_source=newsdata",
                metaDescription,
                "2026-12-11T00:00:00Z",
                "korean",
                List.of("business"),
                false,
                new NewsDataArticle.Source("예시일보", "https://example.com"));
    }

    private NewsDataArticle article(String title, String metaDescription) {
        return new NewsDataArticle(
                "id",
                title,
                "https://example.com/1",
                metaDescription,
                "2026-12-09T00:00:00Z",
                "korean",
                List.of(),
                false,
                null);
    }
}
