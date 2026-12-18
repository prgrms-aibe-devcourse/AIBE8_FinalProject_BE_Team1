package com.readme.domain.news.service;

import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.global.response.CursorResponse;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(NewsListCacheProperties.class)
public class NewsListCache {

    private static final String KEY_FORMAT = "news:list:%s:%s";
    private static final TypeReference<CursorResponse<NewsResponse>> TYPE = new TypeReference<>() {};

    private final StringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper;
    private final NewsListCacheProperties properties;

    public CursorResponse<NewsResponse> getOrLoad(
            Category category, Block block, Supplier<CursorResponse<NewsResponse>> loader) {
        if (!properties.enabled()) {
            return loader.get();
        }

        String key = keyOf(category, block);
        CursorResponse<NewsResponse> cached = read(key);

        if (cached != null) {
            return cached;
        }

        CursorResponse<NewsResponse> loaded = loader.get();
        write(key, loaded);

        return loaded;
    }

    public void evict(Block block) {
        if (!properties.enabled()) {
            return;
        }

        List<String> keys = Arrays.stream(Category.values())
                .map(category -> keyOf(category, block))
                .toList();

        try {
            redisTemplate.delete(keys);
        } catch (DataAccessException e) {
            log.warn("뉴스 목록 캐시 삭제 실패 block={}", block, e);
        }
    }

    private CursorResponse<NewsResponse> read(String key) {
        try {
            String json = redisTemplate.opsForValue().get(key);
            return json == null ? null : jsonMapper.readValue(json, TYPE);
        } catch (DataAccessException | JacksonException e) {
            log.warn("뉴스 목록 캐시 조회 실패 key={}", key, e);
            return null;
        }
    }

    private void write(String key, CursorResponse<NewsResponse> response) {
        try {
            redisTemplate.opsForValue().set(key, jsonMapper.writeValueAsString(response), properties.ttl());
        } catch (DataAccessException | JacksonException e) {
            log.warn("뉴스 목록 캐시 저장 실패 key={}", key, e);
        }
    }

    private String keyOf(Category category, Block block) {
        return KEY_FORMAT.formatted(category.name(), block.name());
    }
}
