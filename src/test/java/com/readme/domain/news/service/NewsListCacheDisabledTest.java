package com.readme.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsFeed;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "readme.news.list-cache.enabled=false")
@Transactional
class NewsListCacheDisabledTest {

    private static final long SOURCE_ID = 990_189L;
    private static final LocalDateTime NEWS_BASE = LocalDateTime.of(2026, 12, 1, 12, 0);

    @Autowired
    private NewsListService newsListService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private NewsListCache newsListCache;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM news_tag");
        jdbcTemplate.update("DELETE FROM article_category");
        jdbcTemplate.update("DELETE FROM news_article");
        redisTemplate.delete(redisTemplate.keys("news:list:*"));
    }

    @Test
    void 캐시가_꺼져_있으면_두_호출_사이에_넣은_기사가_보이고_키가_생기지_않는다() {
        long older = news(NEWS_BASE);
        newsListService.getNews(Category.AI, Block.NEWS, null);
        long newer = news(NEWS_BASE.plusMinutes(1));

        List<Long> ids = newsListService.getNews(Category.AI, Block.NEWS, null).items().stream()
                .map(NewsResponse::id)
                .toList();

        assertThat(ids).containsExactly(newer, older);
        assertThat(redisTemplate.keys("news:list:*")).isEmpty();
    }

    @Test
    void 캐시가_꺼져_있으면_evict를_불러도_키를_지우지_않는다() {
        redisTemplate.opsForValue().set("news:list:AI:REALTIME", "cached");
        redisTemplate.opsForValue().set("news:list:ETC:REALTIME", "cached");

        newsListCache.evict(Block.REALTIME);

        assertThat(redisTemplate.keys("news:list:*"))
                .containsExactlyInAnyOrder("news:list:AI:REALTIME", "news:list:ETC:REALTIME");
    }

    private long news(LocalDateTime publishedAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO article (source_id, guid, title, summary, link, published_at, created_at, updated_at)
                            VALUES (?, ?, '제목', '요약', 'https://example.com', ?, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, SOURCE_ID);
                    statement.setString(2, UUID.randomUUID().toString());
                    statement.setObject(3, publishedAt);
                    return statement;
                },
                keyHolder);
        long articleId = keyHolder.getKey().longValue();
        jdbcTemplate.update(
                """
                INSERT INTO news_article
                    (article_id, publisher_name, publisher_domain, block, is_representative, published_at,
                     created_at, updated_at)
                VALUES (?, ?, ?, ?, true, ?, NOW(6), NOW(6))
                """,
                articleId,
                NewsFeed.TECHCRUNCH.getPublisherName(),
                NewsFeed.TECHCRUNCH.getPublisherDomain(),
                Block.NEWS.name(),
                publishedAt);
        jdbcTemplate.update(
                "INSERT INTO article_category (article_id, category, created_at, updated_at) VALUES (?, ?, NOW(6), NOW(6))",
                articleId,
                Category.AI.name());
        return articleId;
    }
}
