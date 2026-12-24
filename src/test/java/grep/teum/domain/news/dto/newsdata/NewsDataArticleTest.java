package grep.teum.domain.news.dto.newsdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class NewsDataArticleTest {

    @Test
    void UTC_00시는_한국_시간_09시로_바뀐다() {
        assertThat(articleOf("2026-12-09T00:00:00Z").toSeoulPublishedAt())
                .isEqualTo(LocalDateTime.of(2026, 12, 9, 9, 0));
    }

    @Test
    void UTC_15시는_다음날_00시로_바뀐다() {
        assertThat(articleOf("2026-12-09T15:00:00Z").toSeoulPublishedAt())
                .isEqualTo(LocalDateTime.of(2026, 12, 10, 0, 0));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"2026-12-09T09:00:00+09:00", "2026-12-09 00:00:00", "2026-12-09T00:00:00"})
    void UTC_오프셋이_아니거나_형식이_다르면_예외(String publishedAt) {
        assertThatThrownBy(articleOf(publishedAt)::toSeoulPublishedAt)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION);
    }

    @ParameterizedTest
    @CsvSource({
        "https://www.reuters.com/world, reuters.com",
        "https://WWW.Reuters.COM/world, reuters.com",
        "https://m.yna.co.kr/view/1, m.yna.co.kr",
        "https://news.example.com, news.example.com",
        "https://www.m.example.com, m.example.com"
    })
    void 언론사_도메인은_source_url_호스트를_소문자로_바꾸고_앞의_www만_뗀다(String sourceUrl, String expected) {
        NewsDataArticle article =
                articleWith("https://other.com/a/1", new NewsDataArticle.Source("Reuters", sourceUrl));

        assertThat(article.publisherDomain()).isEqualTo(expected);
    }

    @Test
    void source가_없으면_기사_url_호스트를_쓴다() {
        assertThat(articleWith("https://www.BBC.co.uk/news/1", null).publisherDomain())
                .isEqualTo("bbc.co.uk");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "not a url"})
    void source_url에_호스트가_없으면_기사_url_호스트를_쓴다(String sourceUrl) {
        NewsDataArticle article =
                articleWith("https://www.bbc.co.uk/news/1", new NewsDataArticle.Source("BBC", sourceUrl));

        assertThat(article.publisherDomain()).isEqualTo("bbc.co.uk");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "not a url"})
    void 두_주소_모두_호스트가_없으면_예외(String articleUrl) {
        NewsDataArticle article = articleWith(articleUrl, new NewsDataArticle.Source("BBC", null));

        assertThatThrownBy(article::publisherDomain)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWSDATA_LINK_INVALID_EXCEPTION);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void 언론사_이름이_없거나_비면_언론사_도메인을_쓴다(String sourceName) {
        NewsDataArticle article =
                articleWith("https://other.com/a/1", new NewsDataArticle.Source(sourceName, "https://www.reuters.com"));

        assertThat(article.publisherName()).isEqualTo("reuters.com");
    }

    @Test
    void source가_없으면_언론사_이름도_기사_url_호스트다() {
        assertThat(articleWith("https://www.bbc.co.uk/news/1", null).publisherName())
                .isEqualTo("bbc.co.uk");
    }

    @Test
    void 언론사_이름이_있으면_앞뒤_공백을_지워_쓴다() {
        NewsDataArticle article = articleWith(
                "https://other.com/a/1", new NewsDataArticle.Source("  Reuters  ", "https://www.reuters.com"));

        assertThat(article.publisherName()).isEqualTo("Reuters");
    }

    private NewsDataArticle articleWith(String url, NewsDataArticle.Source source) {
        return new NewsDataArticle("id", "제목", url, null, "2026-12-09T00:00:00Z", null, null, false, source);
    }

    private NewsDataArticle articleOf(String publishedAt) {
        return new NewsDataArticle("id", "제목", null, null, publishedAt, null, null, false, null);
    }
}
