package grep.teum.domain.news.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.news.dto.NewsListRow;
import grep.teum.domain.news.dto.RssNewsItem;
import grep.teum.domain.news.dto.newsdata.NewsDataArticle;
import grep.teum.domain.news.dto.newsdata.NewsDataNewsItem;
import grep.teum.domain.news.dto.response.NewsCategoryResponse;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.entity.ArticleCategory;
import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.entity.NewsTag;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class NewsMapperTest {

    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 8, 9, 0);
    private static final String ELLIPSIS = "…";

    private final NewsMapper newsMapper = Mappers.getMapper(NewsMapper.class);

    @Test
    void NewsData_기사를_등록용_값으로_바꾼다() {
        NewsDataArticle article = new NewsDataArticle(
                "nd-1",
                "제목",
                "https://www.reuters.com/world/1",
                "요약",
                "2026-12-09T00:00:00Z",
                "korean",
                List.of("technology"),
                false,
                new NewsDataArticle.Source("Reuters", "https://www.reuters.com"));

        NewsDataNewsItem item = newsMapper.toNewsDataNewsItem(10L, article);

        assertThat(item)
                .isEqualTo(new NewsDataNewsItem(
                        10L, "제목", "요약", "Reuters", "reuters.com", LocalDateTime.of(2026, 12, 9, 9, 0)));
    }

    @Test
    void 목록_한_줄을_기사_응답으로_바꾼다() {
        NewsResponse response = newsMapper.toResponse(row("요약"));

        assertThat(response)
                .isEqualTo(new NewsResponse(101L, "제목", "요약", "https://etoday.co.kr/101", "이투데이", PUBLISHED_AT));
    }

    @Test
    void 목록을_순서대로_기사_응답_목록으로_바꾼다() {
        NewsListRow first = row(101L, "첫 요약");
        NewsListRow second = row(102L, "둘째 요약");

        List<NewsResponse> responses = newsMapper.toResponseList(List.of(first, second));

        assertThat(responses).extracting(NewsResponse::id).containsExactly(101L, 102L);
        assertThat(responses).extracting(NewsResponse::content).containsExactly("첫 요약", "둘째 요약");
    }

    @Test
    void 요약이_150자_이하면_그대로다() {
        String summary = "가".repeat(150);

        assertThat(newsMapper.toResponse(row(summary)).content()).isEqualTo(summary);
    }

    @Test
    void 요약이_151자면_앞_149자에_말줄임표를_붙여_150자다() {
        String summary = "가".repeat(149) + "나다";

        String content = newsMapper.toResponse(row(summary)).content();

        assertThat(content).isEqualTo("가".repeat(149) + ELLIPSIS);
        assertThat(content.codePointCount(0, content.length())).isEqualTo(150);
    }

    @Test
    void 잘린_끝이_공백이면_공백을_지우고_말줄임표를_붙인다() {
        String summary = "가".repeat(148) + " " + "나".repeat(10);

        String content = newsMapper.toResponse(row(summary)).content();

        assertThat(content).isEqualTo("가".repeat(148) + ELLIPSIS);
        assertThat(content.codePointCount(0, content.length())).isEqualTo(149);
    }

    @Test
    void 이모지가_섞인_요약은_이모지를_쪼개지_않고_코드_포인트로_150자다() {
        String summary = "😀".repeat(160);

        String content = newsMapper.toResponse(row(summary)).content();

        assertThat(content).isEqualTo("😀".repeat(149) + ELLIPSIS);
        assertThat(content.codePointCount(0, content.length())).isEqualTo(150);
    }

    @Test
    void 이모지가_섞여도_코드_포인트로_150자_이하면_그대로다() {
        String summary = "😀".repeat(100) + "가".repeat(50);

        assertThat(newsMapper.toResponse(row(summary)).content()).isEqualTo(summary);
    }

    @Test
    void 수집한_글_내용을_RSS_뉴스_항목으로_바꾸고_글_id를_articleId로_옮긴다() {
        ArticleContent content = new ArticleContent(101L, 7L, "제목", "요약", "https://etoday.co.kr/101", PUBLISHED_AT);

        RssNewsItem item = newsMapper.toRssNewsItem(content);

        assertThat(item).isEqualTo(new RssNewsItem(101L, "제목", "요약", PUBLISHED_AT));
    }

    @Test
    void 카테고리를_종류와_화면_이름과_파일_이름으로_바꾼다() {
        NewsCategoryResponse response = newsMapper.toCategoryResponse(Category.DEV);

        assertThat(response).isEqualTo(new NewsCategoryResponse(Category.DEV, "개발/기술", "dev"));
    }

    @Test
    void 카테고리_목록을_순서대로_바꾼다() {
        List<NewsCategoryResponse> responses =
                newsMapper.toCategoryResponseList(List.of(Category.SECURITY, Category.AI));

        assertThat(responses)
                .containsExactly(
                        new NewsCategoryResponse(Category.SECURITY, "보안", "security"),
                        new NewsCategoryResponse(Category.AI, "AI", "ai"));
    }

    @Test
    void 뉴스_기사와_카테고리로_기사_카테고리를_만든다() {
        NewsArticle newsArticle = newsArticle();

        ArticleCategory articleCategory = newsMapper.toArticleCategory(newsArticle, Category.AI);

        assertThat(articleCategory.getArticle()).isSameAs(newsArticle);
        assertThat(articleCategory.getCategory()).isEqualTo(Category.AI);
    }

    @Test
    void 뉴스_기사와_키워드_id로_뉴스_태그를_만든다() {
        NewsArticle newsArticle = newsArticle();

        NewsTag newsTag = newsMapper.toNewsTag(newsArticle, 11L);

        assertThat(newsTag.getArticle()).isSameAs(newsArticle);
        assertThat(newsTag.getKeywordId()).isEqualTo(11L);
    }

    private NewsArticle newsArticle() {
        return new NewsArticle(101L, "이투데이", "etoday.co.kr", Block.REALTIME, PUBLISHED_AT);
    }

    private NewsListRow row(String summary) {
        return row(101L, summary);
    }

    private NewsListRow row(Long articleId, String summary) {
        return new NewsListRow(
                articleId, "제목", summary, "https://etoday.co.kr/" + articleId, "이투데이", "etoday.co.kr", PUBLISHED_AT);
    }
}
