package grep.teum.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import grep.teum.domain.news.dto.newsdata.NewsDataArticle;
import grep.teum.domain.news.dto.newsdata.NewsDataQuery;
import grep.teum.domain.news.dto.newsdata.NewsDataResponse;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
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
import org.springframework.web.util.UriComponentsBuilder;

@RestClientTest(value = NewsDataClient.class, properties = "NEWSDATA_API_KEY=test-key")
class NewsDataClientTest {

    private static final NewsDataQuery QUERY =
            new NewsDataQuery("business", "ko", "삼성전자 OR SK하이닉스", LocalDateTime.of(2026, 12, 10, 17, 0));

    private static final String SUCCESS_BODY = """
            {
              "status": "success",
              "total_results": 1,
              "results": [
                {
                  "id": "0123456789abcdef0123456789abcdef",
                  "title": "삼성전자 실적 발표",
                  "url": "https://example.com/1",
                  "meta_description": "요약",
                  "published_at": "2026-12-09T00:00:00Z",
                  "language": "korean",
                  "category": ["business"],
                  "keyword": ["반도체"],
                  "duplicate": false,
                  "media": {"image_url": null, "video_url": null},
                  "source": {"name": "예시일보", "url": "https://example.com", "icon_url": null, "priority": 100},
                  "ai": {"summary": null, "sentiment": null, "tag": null}
                }
              ],
              "next_page": "next-token"
            }
            """;

    @Autowired
    private NewsDataClient newsDataClient;

    @Autowired
    private MockRestServiceServer server;

    @Test
    void 요청에_키_헤더와_조건_파라미터를_붙이고_응답을_변환한다() {
        server.expect(requestTo(Matchers.startsWith(NewsDataClient.BASE_URL + "/2/news?")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-ACCESS-KEY", "test-key"))
                .andExpect(queryParam("category", "business"))
                .andExpect(queryParam("language", "ko"))
                .andExpect(queryParam(
                        "q_in_title",
                        "%EC%82%BC%EC%84%B1%EC%A0%84%EC%9E%90%20OR%20SK%ED%95%98%EC%9D%B4%EB%8B%89%EC%8A%A4"))
                .andExpect(queryParam("remove_duplicate", "1"))
                .andExpect(request -> assertThat(request.getURI().getQuery())
                        .doesNotContain("qInTitle", "removeduplicate", "timezone"))
                .andRespond(withSuccess(SUCCESS_BODY, MediaType.APPLICATION_JSON));

        NewsDataResponse response = newsDataClient.fetchNews(QUERY, null);

        server.verify();
        assertThat(response.status()).isEqualTo("success");
        assertThat(response.totalResults()).isEqualTo(1);
        assertThat(response.nextPage()).isEqualTo("next-token");
        NewsDataArticle article = response.results().getFirst();
        assertThat(article.id()).isEqualTo("0123456789abcdef0123456789abcdef");
        assertThat(article.url()).isEqualTo("https://example.com/1");
        assertThat(article.metaDescription()).isEqualTo("요약");
        assertThat(article.source()).isEqualTo(new NewsDataArticle.Source("예시일보", "https://example.com"));
        assertThat(article.category()).containsExactly("business");
        assertThat(article.toSeoulPublishedAt()).isEqualTo(LocalDateTime.of(2026, 12, 9, 9, 0));
    }

    @Test
    void 서울_시각_from_date를_UTC로_바꿔_보낸다() {
        server.expect(requestTo(Matchers.startsWith(NewsDataClient.BASE_URL + "/2/news?")))
                .andExpect(queryParam("from_date", "2026-12-10%2008:00:00"))
                .andRespond(withSuccess(SUCCESS_BODY, MediaType.APPLICATION_JSON));

        newsDataClient.fetchNews(QUERY, null);

        server.verify();
    }

    @Test
    void 첫_페이지는_page_파라미터를_붙이지_않는다() {
        server.expect(requestTo(Matchers.startsWith(NewsDataClient.BASE_URL + "/2/news?")))
                .andExpect(request -> assertThat(UriComponentsBuilder.fromUri(request.getURI())
                                .build()
                                .getQueryParams())
                        .doesNotContainKey("page"))
                .andRespond(withSuccess(SUCCESS_BODY, MediaType.APPLICATION_JSON));

        newsDataClient.fetchNews(QUERY, null);

        server.verify();
    }

    @Test
    void 다음_페이지는_이전_응답의_next_page를_page로_붙인다() {
        server.expect(requestTo(Matchers.startsWith(NewsDataClient.BASE_URL + "/2/news?")))
                .andExpect(queryParam("page", "next-token"))
                .andExpect(queryParam("category", "business"))
                .andRespond(withSuccess(SUCCESS_BODY, MediaType.APPLICATION_JSON));

        newsDataClient.fetchNews(QUERY, "next-token");

        server.verify();
    }

    @Test
    void 응답의_next_page를_담고_마지막_페이지면_null이다() {
        server.expect(requestTo(Matchers.startsWith(NewsDataClient.BASE_URL)))
                .andRespond(withSuccess(SUCCESS_BODY, MediaType.APPLICATION_JSON));
        server.expect(requestTo(Matchers.startsWith(NewsDataClient.BASE_URL)))
                .andRespond(withSuccess(
                        "{\"status\":\"success\",\"total_results\":0,\"results\":[]}", MediaType.APPLICATION_JSON));

        NewsDataResponse firstPage = newsDataClient.fetchNews(QUERY, null);
        NewsDataResponse lastPage = newsDataClient.fetchNews(QUERY, firstPage.nextPage());

        server.verify();
        assertThat(firstPage.nextPage()).isEqualTo("next-token");
        assertThat(lastPage.nextPage()).isNull();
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

        assertThatThrownBy(() -> newsDataClient.fetchNews(QUERY, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
    }
}
