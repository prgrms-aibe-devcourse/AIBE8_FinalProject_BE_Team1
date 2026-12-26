package grep.teum.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.news.dto.NewsArticleCreateResult;
import grep.teum.domain.news.dto.NewsArticleCreateResult.Status;
import grep.teum.domain.news.dto.RssNewsItem;
import grep.teum.domain.news.dto.newsdata.NewsDataNewsItem;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.entity.ArticleCategory;
import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsFeed;
import grep.teum.domain.news.repository.ArticleCategoryRepository;
import grep.teum.domain.news.repository.NewsArticleRepository;
import grep.teum.domain.news.repository.NewsTagRepository;
import grep.teum.global.response.CursorResponse;
import jakarta.persistence.EntityManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class NewsArticleServiceTest {

    private static final long ARTICLE_ID = 900101L;
    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 9, 9, 0);
    private static final long SOURCE_ID = 990_279L;
    private static final String SADD_LONG = "'사드기밀 유출' 정의용-정경두 1심 선고유예…서주석 집행유예 2년";
    private static final String SADD_SHORT = "사드기밀 유출 정의용 정경두 1심 선고유예";

    @Autowired
    private NewsArticleService newsArticleService;

    @Autowired
    private NewsArticleRepository newsArticleRepository;

    @Autowired
    private ArticleCategoryRepository articleCategoryRepository;

    @Autowired
    private NewsTagRepository newsTagRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private NewsListService newsListService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void 수집_키워드가_걸린_이투데이_글은_뉴스_정보와_카테고리와_태그가_저장된다() {
        NewsArticleCreateResult result = newsArticleService.createNewsArticle(NewsFeed.ETODAY, item("오픈AI, 새 모델 공개"));
        flushAndClear();

        NewsArticle saved = newsArticleRepository.findById(ARTICLE_ID).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.SAVED);
        assertThat(result.categories()).containsExactly(Category.AI);
        assertThat(saved.getPublisherName()).isEqualTo("이투데이");
        assertThat(saved.getPublisherDomain()).isEqualTo("etoday.co.kr");
        assertThat(saved.getBlock()).isEqualTo(Block.REALTIME);
        assertThat(saved.getPublishedAt()).isEqualTo(PUBLISHED_AT);
        assertThat(categoriesOf(ARTICLE_ID)).containsExactly(Category.AI);
        assertThat(tagCountOf(ARTICLE_ID)).isEqualTo(2);
    }

    @Test
    void 같은_글을_두_번_넣어도_한_번만_저장된다() {
        newsArticleService.createNewsArticle(NewsFeed.ETODAY, item("오픈AI, 새 모델 공개"));
        flushAndClear();

        NewsArticleCreateResult second = newsArticleService.createNewsArticle(NewsFeed.ETODAY, item("오픈AI, 새 모델 공개"));
        flushAndClear();

        assertThat(second.status()).isEqualTo(Status.SKIPPED);
        assertThat(second.categories()).isEmpty();
        assertThat(newsArticleRepository.findById(ARTICLE_ID)).isPresent();
        assertThat(categoriesOf(ARTICLE_ID)).hasSize(1);
        assertThat(tagCountOf(ARTICLE_ID)).isEqualTo(2);
    }

    @Test
    void 이투데이에서_수집_키워드가_없는_글은_아무것도_저장되지_않는다() {
        NewsArticleCreateResult result = newsArticleService.createNewsArticle(NewsFeed.ETODAY, item("현대차, 미국 공장 증설"));
        flushAndClear();

        assertThat(result.status()).isEqualTo(Status.EXCLUDED);
        assertThat(newsArticleRepository.findById(ARTICLE_ID)).isEmpty();
        assertThat(categoriesOf(ARTICLE_ID)).isEmpty();
        assertThat(tagCountOf(ARTICLE_ID)).isZero();
    }

    @Test
    void TechCrunch_글이_어느_키워드에도_안_걸리면_ETC로_저장된다() {
        NewsArticleCreateResult result =
                newsArticleService.createNewsArticle(NewsFeed.TECHCRUNCH, item("Apple said it will ship a new laptop"));
        flushAndClear();

        assertThat(result.status()).isEqualTo(Status.SAVED);
        assertThat(result.categories()).containsExactly(Category.ETC);
        assertThat(newsArticleRepository.findById(ARTICLE_ID).orElseThrow().getPublisherName())
                .isEqualTo("TechCrunch");
        assertThat(categoriesOf(ARTICLE_ID)).containsExactly(Category.ETC);
        assertThat(tagCountOf(ARTICLE_ID)).isZero();
    }

    @Test
    void TechCrunch_글이_수집_키워드가_아닌_키워드에만_걸려도_걸린_카테고리로_저장된다() {
        NewsArticleCreateResult result =
                newsArticleService.createNewsArticle(NewsFeed.TECHCRUNCH, item("현대차, 미국 공장 증설"));
        flushAndClear();

        assertThat(result.status()).isEqualTo(Status.SAVED);
        assertThat(result.categories()).containsExactly(Category.BIGTECH);
        assertThat(categoriesOf(ARTICLE_ID)).containsExactly(Category.BIGTECH);
        assertThat(tagCountOf(ARTICLE_ID)).isEqualTo(1);
    }

    @Test
    void NewsData_기사는_뉴스_블록으로_언론사_정보와_카테고리와_태그가_저장된다() {
        NewsArticleCreateResult result =
                newsArticleService.createNewsDataArticle(newsDataItem("오픈AI, 새 모델 공개"), Category.AI);
        flushAndClear();

        NewsArticle saved = newsArticleRepository.findById(ARTICLE_ID).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.SAVED);
        assertThat(result.categories()).containsExactly(Category.AI);
        assertThat(saved.getBlock()).isEqualTo(Block.NEWS);
        assertThat(saved.getPublisherName()).isEqualTo("Reuters");
        assertThat(saved.getPublisherDomain()).isEqualTo("reuters.com");
        assertThat(saved.getPublishedAt()).isEqualTo(PUBLISHED_AT);
        assertThat(saved.isRepresentative()).isTrue();
        assertThat(categoriesOf(ARTICLE_ID)).containsExactly(Category.AI);
        assertThat(tagCountOf(ARTICLE_ID)).isEqualTo(2);
    }

    @Test
    void NewsData_기사가_어느_키워드에도_안_걸리면_버리지_않고_검색한_카테고리로_저장된다() {
        NewsArticleCreateResult result = newsArticleService.createNewsDataArticle(
                newsDataItem("Apple said it will ship a new laptop"), Category.DEV);
        flushAndClear();

        assertThat(result.status()).isEqualTo(Status.SAVED);
        assertThat(result.categories()).containsExactly(Category.DEV);
        assertThat(newsArticleRepository.findById(ARTICLE_ID).orElseThrow().getBlock())
                .isEqualTo(Block.NEWS);
        assertThat(categoriesOf(ARTICLE_ID)).containsExactly(Category.DEV);
        assertThat(tagCountOf(ARTICLE_ID)).isZero();
    }

    @Test
    void NewsData_기사는_걸린_카테고리와_검색한_카테고리에_모두_저장된다() {
        NewsArticleCreateResult result =
                newsArticleService.createNewsDataArticle(newsDataItem("오픈AI, 새 모델 공개"), Category.DEV);
        flushAndClear();

        assertThat(result.categories()).containsExactlyInAnyOrder(Category.AI, Category.DEV);
        assertThat(categoriesOf(ARTICLE_ID)).containsExactlyInAnyOrder(Category.AI, Category.DEV);
        assertThat(tagCountOf(ARTICLE_ID)).isEqualTo(2);
    }

    @Test
    void 이미_등록된_NewsData_기사는_건너뛰고_더_저장하지_않는다() {
        newsArticleService.createNewsDataArticle(newsDataItem("Apple said it will ship a new laptop"), Category.DEV);
        flushAndClear();

        NewsArticleCreateResult second =
                newsArticleService.createNewsDataArticle(newsDataItem("오픈AI, 새 모델 공개"), Category.AI);
        flushAndClear();

        assertThat(second.status()).isEqualTo(Status.SKIPPED);
        assertThat(second.categories()).isEmpty();
        assertThat(categoriesOf(ARTICLE_ID)).containsExactly(Category.DEV);
        assertThat(tagCountOf(ARTICLE_ID)).isZero();
    }

    @Test
    void 같은_사건의_NewsData_기사_둘이면_두_번째는_대표가_아니고_사건이_같다() {
        newsArticleService.createNewsDataArticle(newsDataItem(ARTICLE_ID, SADD_LONG), Category.AI);
        newsArticleService.createNewsDataArticle(newsDataItem(ARTICLE_ID + 1, SADD_SHORT), Category.AI);
        flushAndClear();

        Map<String, Object> first = newsArticleRow(ARTICLE_ID);
        Map<String, Object> second = newsArticleRow(ARTICLE_ID + 1);
        assertThat(first.get("event_id")).isNotNull();
        assertThat(second.get("event_id")).isEqualTo(first.get("event_id"));
        assertThat(first.get("is_representative")).isEqualTo(true);
        assertThat(second.get("is_representative")).isEqualTo(false);
    }

    @Test
    void RSS_기사는_사건이_없다() {
        newsArticleService.createNewsArticle(NewsFeed.ETODAY, item("오픈AI, 새 모델 공개"));
        flushAndClear();

        assertThat(newsArticleRow(ARTICLE_ID).get("event_id")).isNull();
    }

    @Test
    void 목록에는_묶인_두_번째_기사가_빠지고_대표만_나온다() {
        long firstId = insertArticle();
        long secondId = insertArticle();
        Category category = newsArticleService
                .createNewsDataArticle(newsDataItem(firstId, SADD_LONG), Category.AI)
                .categories()
                .iterator()
                .next();
        newsArticleService.createNewsDataArticle(newsDataItem(secondId, SADD_SHORT), Category.AI);
        flushAndClear();
        redisTemplate.delete(redisTemplate.keys("news:list:*"));

        CursorResponse<NewsResponse> response = newsListService.getNews(category, Block.NEWS, null);

        assertThat(response.items())
                .extracting(NewsResponse::id)
                .contains(firstId)
                .doesNotContain(secondId);
    }

    private static NewsDataNewsItem newsDataItem(String title) {
        return new NewsDataNewsItem(ARTICLE_ID, title, null, "Reuters", "reuters.com", PUBLISHED_AT);
    }

    private static NewsDataNewsItem newsDataItem(long articleId, String title) {
        return new NewsDataNewsItem(articleId, title, null, "Reuters", "reuters.com", PUBLISHED_AT);
    }

    private static RssNewsItem item(String title) {
        return new RssNewsItem(ARTICLE_ID, title, null, PUBLISHED_AT);
    }

    private List<Category> categoriesOf(long articleId) {
        return articleCategoryRepository.findAll().stream()
                .filter(articleCategory -> articleCategory.getArticle().getArticleId() == articleId)
                .map(ArticleCategory::getCategory)
                .toList();
    }

    private long tagCountOf(long articleId) {
        return newsTagRepository.findAll().stream()
                .filter(newsTag -> newsTag.getArticle().getArticleId() == articleId)
                .count();
    }

    private Map<String, Object> newsArticleRow(long articleId) {
        return jdbcTemplate.queryForMap(
                "SELECT event_id, is_representative FROM news_article WHERE article_id = ?", articleId);
    }

    private long insertArticle() {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO article (source_id, guid, title, summary, link, published_at, created_at, updated_at)
                            VALUES (?, ?, '제목', '요약', 'https://example.com', ?, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, SOURCE_ID);
                    statement.setString(2, UUID.randomUUID().toString());
                    statement.setObject(3, PUBLISHED_AT);
                    return statement;
                },
                keyHolder);
        return keyHolder.getKey().longValue();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
