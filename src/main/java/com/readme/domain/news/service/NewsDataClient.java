package com.readme.domain.news.service;

import com.readme.domain.news.dto.NewsDataQuery;
import com.readme.domain.news.dto.NewsDataResponse;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
public class NewsDataClient {

    static final String BASE_URL = "https://newsdata.io/api";
    private static final String LATEST_PATH = "/1/latest";
    private static final String API_KEY_HEADER = "X-ACCESS-KEY";
    private static final String REMOVE_DUPLICATE = "1";

    private final RestClient restClient;

    public NewsDataClient(RestClient.Builder restClientBuilder, @Value("${NEWSDATA_API_KEY:}") String apiKey) {
        this.restClient = restClientBuilder
                .baseUrl(BASE_URL)
                .defaultHeader(API_KEY_HEADER, apiKey)
                .build();
    }

    public NewsDataResponse fetchLatest(NewsDataQuery query) {
        try {
            return restClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path(LATEST_PATH)
                            .queryParam("category", query.category())
                            .queryParam("language", query.language())
                            .queryParam("qInTitle", query.titleKeywords())
                            .queryParam("removeduplicate", REMOVE_DUPLICATE)
                            .build())
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new BusinessException(toErrorCode(response.getStatusCode()));
                    })
                    .body(NewsDataResponse.class);
        } catch (RestClientException e) {
            log.warn("NewsData.io 호출 실패: category={}", query.category(), e);
            throw new BusinessException(ErrorCode.NEWSDATA_UNAVAILABLE_EXCEPTION);
        }
    }

    private ErrorCode toErrorCode(HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return ErrorCode.NEWSDATA_UNAVAILABLE_EXCEPTION;
        }
        if (status.isSameCodeAs(HttpStatus.UNAUTHORIZED)) {
            return ErrorCode.NEWSDATA_UNAUTHORIZED_EXCEPTION;
        }
        if (status.isSameCodeAs(HttpStatus.FORBIDDEN)) {
            return ErrorCode.NEWSDATA_FORBIDDEN_EXCEPTION;
        }
        if (status.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
            return ErrorCode.NEWSDATA_RATE_LIMITED_EXCEPTION;
        }
        return ErrorCode.NEWSDATA_INVALID_REQUEST_EXCEPTION;
    }
}
