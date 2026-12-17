package com.readme.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.global.response.CursorResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

class NewsListCacheTest {

    private static final String KEY = "news:list:AI:NEWS";
    private static final Duration TTL = Duration.ofMinutes(10);

    private StringRedisTemplate redisTemplate;
    private NewsListCache cache;

    @BeforeEach
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        cache = new NewsListCache(redisTemplate, JsonMapper.builder().build(), new NewsListCacheProperties(true, TTL));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 레디스_연결이_실패하면_loader_결과를_그대로_돌려주고_예외를_밖으로_던지지_않는다() {
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        RedisConnectionFailureException failure = new RedisConnectionFailureException("redis down");
        given(valueOperations.get(KEY)).willThrow(failure);
        willThrow(failure).given(valueOperations).set(eq(KEY), anyString(), any(Duration.class));
        CursorResponse<NewsResponse> loaded = CursorResponse.of(
                List.of(new NewsResponse(
                        1L, "제목", "요약", "https://example.com", "TechCrunch", LocalDateTime.of(2026, 12, 1, 12, 0))),
                null,
                false);

        CursorResponse<NewsResponse> result = cache.getOrLoad(Category.AI, Block.NEWS, () -> loaded);

        assertThat(result).isSameAs(loaded);
        verify(valueOperations).set(eq(KEY), anyString(), eq(TTL));
    }

    @Test
    void evict는_그_블록의_카테고리별_키_6개를_한_번에_지운다() {
        cache.evict(Block.REALTIME);

        verify(redisTemplate, times(1))
                .delete(List.of(
                        "news:list:AI:REALTIME",
                        "news:list:DEV:REALTIME",
                        "news:list:SECURITY:REALTIME",
                        "news:list:BIGTECH:REALTIME",
                        "news:list:STARTUP:REALTIME",
                        "news:list:ETC:REALTIME"));
    }

    @Test
    void evict에서_레디스_연결이_실패해도_예외를_밖으로_던지지_않는다() {
        given(redisTemplate.delete(anyCollection())).willThrow(new RedisConnectionFailureException("redis down"));

        assertThatCode(() -> cache.evict(Block.REALTIME)).doesNotThrowAnyException();

        verify(redisTemplate).delete(anyCollection());
    }
}
