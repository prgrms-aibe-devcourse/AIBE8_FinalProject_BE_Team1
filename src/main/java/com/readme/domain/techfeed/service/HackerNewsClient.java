package com.readme.domain.techfeed.service;

import com.readme.domain.techfeed.dto.HnApiItem;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Hacker News 공식 API 호출만 맡는다. 실패하면 RestClientException을 우리 예외로 바꿔 던진다.
 * baseUrl은 source.url (예: https://hacker-news.firebaseio.com/v0)이다.
 */
@Slf4j
@Component
public class HackerNewsClient {

    private final RestClient restClient;

    public HackerNewsClient(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    public List<Long> getTopStoryIds(String baseUrl) {
        return getStoryIds(baseUrl + "/topstories.json");
    }

    public List<Long> getNewStoryIds(String baseUrl) {
        return getStoryIds(baseUrl + "/newstories.json");
    }

    public List<Long> getJobStoryIds(String baseUrl) {
        return getStoryIds(baseUrl + "/jobstories.json");
    }

    // 없는 id면 HN이 본문으로 null을 준다
    public Optional<HnApiItem> findItem(String baseUrl, Long hnId) {
        String url = baseUrl + "/item/" + hnId + ".json";
        return Optional.ofNullable(
                call(url, () -> restClient.get().uri(url).retrieve().body(HnApiItem.class)));
    }

    private List<Long> getStoryIds(String url) {
        Long[] storyIds = call(url, () -> restClient.get().uri(url).retrieve().body(Long[].class));
        return storyIds == null ? List.of() : List.of(storyIds);
    }

    private <T> T call(String url, Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientException e) {
            log.warn("Hacker News API 호출 실패: {}", url, e);
            throw new BusinessException(ErrorCode.HN_API_CALL_FAILED_EXCEPTION);
        }
    }
}
