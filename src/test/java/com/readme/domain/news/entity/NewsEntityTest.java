package com.readme.domain.news.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.repository.ArticleCategoryRepository;
import com.readme.domain.news.repository.NewsArticleRepository;
import com.readme.domain.news.repository.NewsEventRepository;
import com.readme.domain.news.repository.NewsTagRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class NewsEntityTest {

    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 7, 9, 0);

    @Autowired
    private NewsArticleRepository newsArticleRepository;

    @Autowired
    private NewsEventRepository newsEventRepository;

    @Autowired
    private ArticleCategoryRepository articleCategoryRepository;

    @Autowired
    private NewsTagRepository newsTagRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 뉴스_기사를_저장하면_대표_기사로_조회된다() {
        newsArticleRepository.save(newsArticle(900001L));
        flushAndClear();

        NewsArticle found = newsArticleRepository.findById(900001L).orElseThrow();

        assertThat(found.isRepresentative()).isTrue();
        assertThat(found.getBlock()).isEqualTo(Block.REALTIME);
        assertThat(found.getPublisherDomain()).isEqualTo("etoday.co.kr");
        assertThat(found.getPublishedAt()).isEqualTo(PUBLISHED_AT);
        assertThat(found.getEvent()).isNull();
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void 사건을_저장하면_id와_생성_시각이_채워진다() {
        NewsEvent saved = newsEventRepository.save(new NewsEvent(Block.NEWS, "엔비디아 실적 발표"));
        flushAndClear();

        NewsEvent found = newsEventRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getBlock()).isEqualTo(Block.NEWS);
        assertThat(found.getRepNouns()).isEqualTo("엔비디아 실적 발표");
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void 한_기사에_여러_카테고리를_저장할_수_있다() {
        NewsArticle article = newsArticleRepository.save(newsArticle(900002L));
        ArticleCategory ai = articleCategoryRepository.save(new ArticleCategory(article, Category.AI));
        ArticleCategory bigtech = articleCategoryRepository.save(new ArticleCategory(article, Category.BIGTECH));
        flushAndClear();

        ArticleCategory foundAi = articleCategoryRepository.findById(ai.getId()).orElseThrow();
        ArticleCategory foundBigtech =
                articleCategoryRepository.findById(bigtech.getId()).orElseThrow();

        assertThat(foundAi.getCategory()).isEqualTo(Category.AI);
        assertThat(foundAi.getArticle().getArticleId()).isEqualTo(900002L);
        assertThat(foundBigtech.getCategory()).isEqualTo(Category.BIGTECH);
    }

    @Test
    void 같은_기사에_같은_카테고리는_두_번_저장되지_않는다() {
        NewsArticle article = newsArticleRepository.save(newsArticle(900003L));
        articleCategoryRepository.saveAndFlush(new ArticleCategory(article, Category.AI));

        assertThatThrownBy(() -> articleCategoryRepository.saveAndFlush(new ArticleCategory(article, Category.AI)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 한_기사에_여러_키워드_태그를_저장할_수_있다() {
        NewsArticle article = newsArticleRepository.save(newsArticle(900004L));
        NewsTag first = newsTagRepository.save(new NewsTag(article, 1L));
        NewsTag second = newsTagRepository.save(new NewsTag(article, 2L));
        flushAndClear();

        NewsTag foundFirst = newsTagRepository.findById(first.getId()).orElseThrow();
        NewsTag foundSecond = newsTagRepository.findById(second.getId()).orElseThrow();

        assertThat(foundFirst.getKeywordId()).isEqualTo(1L);
        assertThat(foundFirst.getArticle().getArticleId()).isEqualTo(900004L);
        assertThat(foundSecond.getKeywordId()).isEqualTo(2L);
    }

    @Test
    void 같은_기사에_같은_키워드_태그는_두_번_저장되지_않는다() {
        NewsArticle article = newsArticleRepository.save(newsArticle(900005L));
        newsTagRepository.saveAndFlush(new NewsTag(article, 1L));

        assertThatThrownBy(() -> newsTagRepository.saveAndFlush(new NewsTag(article, 1L)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private NewsArticle newsArticle(Long articleId) {
        return new NewsArticle(articleId, "이투데이", "etoday.co.kr", Block.REALTIME, PUBLISHED_AT);
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
