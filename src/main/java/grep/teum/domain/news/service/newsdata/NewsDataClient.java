package grep.teum.domain.news.service.newsdata;

import grep.teum.domain.news.dto.newsdata.NewsDataQuery;
import grep.teum.domain.news.dto.newsdata.NewsDataResponse;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
@EnableConfigurationProperties(NewsDataProperties.class)
public class NewsDataClient {

    static final String BASE_URL = "https://newsdata.io/api";
    private static final String NEWS_PATH = "/2/news";
    private static final String API_KEY_HEADER = "X-ACCESS-KEY";
    private static final String REMOVE_DUPLICATE = "1";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter FROM_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final RestClient restClient;

    public NewsDataClient(RestClient.Builder restClientBuilder, @Value("${NEWSDATA_API_KEY:}") String apiKey) {
        this.restClient = restClientBuilder
                .baseUrl(BASE_URL)
                .defaultHeader(API_KEY_HEADER, apiKey)
                .build();
    }

    public NewsDataResponse fetchNews(NewsDataQuery query, String page) {
        try {
            return restClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path(NEWS_PATH)
                            .queryParam("category", query.category())
                            .queryParam("language", query.language())
                            .queryParam("q_in_title", query.titleKeywords())
                            .queryParam("remove_duplicate", REMOVE_DUPLICATE)
                            .queryParam("from_date", toUtcFromDate(query.fromDate()))
                            .queryParamIfPresent("page", Optional.ofNullable(page))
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

    private String toUtcFromDate(LocalDateTime seoulFromDate) {
        return seoulFromDate.atZone(SEOUL).withZoneSameInstant(ZoneOffset.UTC).format(FROM_DATE_FORMAT);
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
