package com.readme.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.news.dto.NewsArticleCreateResult;
import com.readme.domain.news.dto.NewsArticleCreateResult.Status;
import com.readme.domain.news.dto.NewsDataNewsItem;
import com.readme.domain.news.dto.RssNewsItem;
import com.readme.domain.news.entity.ArticleCategory;
import com.readme.domain.news.entity.NewsArticle;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsFeed;
import com.readme.domain.news.repository.ArticleCategoryRepository;
import com.readme.domain.news.repository.NewsArticleRepository;
import com.readme.domain.news.repository.NewsTagRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class NewsArticleServiceTest {

    private static final long ARTICLE_ID = 900101L;
    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 9, 9, 0);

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
        NewsArticleCreateResult result = newsArticleService.createNewsDataArticle(newsDataItem("오픈AI, 새 모델 공개"));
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
    void NewsData_기사가_어느_키워드에도_안_걸리면_버리지_않고_ETC로_저장된다() {
        NewsArticleCreateResult result =
                newsArticleService.createNewsDataArticle(newsDataItem("Apple said it will ship a new laptop"));
        flushAndClear();

        assertThat(result.status()).isEqualTo(Status.SAVED);
        assertThat(result.categories()).containsExactly(Category.ETC);
        assertThat(newsArticleRepository.findById(ARTICLE_ID).orElseThrow().getBlock())
                .isEqualTo(Block.NEWS);
        assertThat(categoriesOf(ARTICLE_ID)).containsExactly(Category.ETC);
        assertThat(tagCountOf(ARTICLE_ID)).isZero();
    }

    @Test
    void 이미_등록된_NewsData_기사는_건너뛰고_더_저장하지_않는다() {
        newsArticleService.createNewsDataArticle(newsDataItem("Apple said it will ship a new laptop"));
        flushAndClear();

        NewsArticleCreateResult second = newsArticleService.createNewsDataArticle(newsDataItem("오픈AI, 새 모델 공개"));
        flushAndClear();

        assertThat(second.status()).isEqualTo(Status.SKIPPED);
        assertThat(second.categories()).isEmpty();
        assertThat(categoriesOf(ARTICLE_ID)).containsExactly(Category.ETC);
        assertThat(tagCountOf(ARTICLE_ID)).isZero();
    }

    private static NewsDataNewsItem newsDataItem(String title) {
        return new NewsDataNewsItem(ARTICLE_ID, title, null, "Reuters", "reuters.com", PUBLISHED_AT);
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

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
