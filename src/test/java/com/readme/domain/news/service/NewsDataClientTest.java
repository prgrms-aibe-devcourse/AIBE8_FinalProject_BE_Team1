package com.readme.domain.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.readme.domain.news.dto.NewsDataArticle;
import com.readme.domain.news.dto.NewsDataQuery;
import com.readme.domain.news.dto.NewsDataResponse;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.LocalDateTime;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

@RestClientTest(value = NewsDataClient.class, properties = "NEWSDATA_API_KEY=test-key")
class NewsDataClientTest {

    private static final NewsDataQuery QUERY = new NewsDataQuery("business", "ko", "삼성전자 OR SK하이닉스");

    private static final String SUCCESS_BODY = """
            {
              "status": "success",
              "totalResults": 1,
              "results": [
                {
                  "article_id": "abc123",
                  "title": "삼성전자 실적 발표",
                  "link": "https://example.com/1",
                  "description": "요약",
                  "pubDate": "2026-12-09 00:00:00",
                  "pubDateTZ": "UTC",
                  "source_name": "예시일보",
                  "source_url": "https://example.com",
                  "language": "korean",
                  "category": ["business"],
                  "duplicate": false,
                  "sentiment": "neutral"
                }
              ],
              "nextPage": "next-token"
            }
            """;

    @Autowired
    private NewsDataClient newsDataClient;

    @Autowired
    private MockRestServiceServer server;

    @Test
    void 요청에_키_헤더와_조건_파라미터를_붙이고_응답을_변환한다() {
        server.expect(requestTo(Matchers.startsWith(NewsDataClient.BASE_URL + "/1/latest?")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-ACCESS-KEY", "test-key"))
                .andExpect(queryParam("category", "business"))
                .andExpect(queryParam("language", "ko"))
                .andExpect(queryParam(
                        "qInTitle",
                        "%EC%82%BC%EC%84%B1%EC%A0%84%EC%9E%90%20OR%20SK%ED%95%98%EC%9D%B4%EB%8B%89%EC%8A%A4"))
                .andExpect(queryParam("removeduplicate", "1"))
                .andRespond(withSuccess(SUCCESS_BODY, MediaType.APPLICATION_JSON));

        NewsDataResponse response = newsDataClient.fetchLatest(QUERY);

        server.verify();
        assertThat(response.status()).isEqualTo("success");
        assertThat(response.nextPage()).isEqualTo("next-token");
        NewsDataArticle article = response.results().getFirst();
        assertThat(article.articleId()).isEqualTo("abc123");
        assertThat(article.sourceName()).isEqualTo("예시일보");
        assertThat(article.category()).containsExactly("business");
        assertThat(article.toSeoulPublishedAt()).isEqualTo(LocalDateTime.of(2026, 12, 9, 9, 0));
    }

    @ParameterizedTest
    @CsvSource({
        "401, NEWSDATA_UNAUTHORIZED_EXCEPTION",
        "403, NEWSDATA_FORBIDDEN_EXCEPTION",
        "422, NEWSDATA_INVALID_REQUEST_EXCEPTION",
        "429, NEWSDATA_RATE_LIMITED_EXCEPTION",
        "500, NEWSDATA_UNAVAILABLE_EXCEPTION",
        "503, NEWSDATA_UNAVAILABLE_EXCEPTION"
    })
    void 오류_상태_코드를_우리_예외로_바꾼다(int status, ErrorCode expected) {
        server.expect(requestTo(Matchers.startsWith(NewsDataClient.BASE_URL)))
                .andRespond(withStatus(HttpStatus.valueOf(status))
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"status\":\"error\",\"results\":{\"message\":\"m\",\"code\":\"c\"}}"));

        assertThatThrownBy(() -> newsDataClient.fetchLatest(QUERY))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
    }
}
