package com.readme.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.global.response.CursorResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

class NewsListCacheTest {

    private static final String KEY = "news:list:AI:NEWS";

    @Test
    @SuppressWarnings("unchecked")
    void 레디스_연결이_실패하면_loader_결과를_그대로_돌려주고_예외를_밖으로_던지지_않는다() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        RedisConnectionFailureException failure = new RedisConnectionFailureException("redis down");
        given(valueOperations.get(KEY)).willThrow(failure);
        willThrow(failure).given(valueOperations).set(eq(KEY), anyString(), any(Duration.class));
        NewsListCache cache = new NewsListCache(
                redisTemplate, JsonMapper.builder().build(), new NewsListCacheProperties(true, Duration.ofMinutes(10)));
        CursorResponse<NewsResponse> loaded = CursorResponse.of(
                List.of(new NewsResponse(
                        1L, "제목", "요약", "https://example.com", "TechCrunch", LocalDateTime.of(2026, 12, 1, 12, 0))),
                null,
                false);

        CursorResponse<NewsResponse> result = cache.getOrLoad(Category.AI, Block.NEWS, () -> loaded);

        assertThat(result).isSameAs(loaded);
        verify(valueOperations).set(eq(KEY), anyString(), eq(Duration.ofMinutes(10)));
    }
}
