package grep.teum.domain.job.service;

import grep.teum.domain.job.dto.GreenhouseJobListResponse;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 회사 채용 페이지의 공개 API(Greenhouse Job Board API)를 부른다. 인증키가 필요 없다.
 */
@Slf4j
@Component
public class GreenhouseClient {

    // 부서와 본문은 content=true일 때만 온다
    private static final String JOBS_PATH = "/{board}/jobs?content=true";

    private final RestClient restClient;

    public GreenhouseClient(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    public List<GreenhouseJobListResponse.Job> getJobs(String baseUrl, String board) {
        GreenhouseJobListResponse response = call(baseUrl, board);
        if (response == null || response.jobs() == null) {
            log.warn("Greenhouse API 응답에 공고 목록이 없음: board={}", board);
            throw new BusinessException(ErrorCode.GREENHOUSE_API_CALL_FAILED_EXCEPTION);
        }
        return response.jobs();
    }

    private GreenhouseJobListResponse call(String baseUrl, String board) {
        try {
            return restClient.get().uri(baseUrl + JOBS_PATH, board).retrieve().body(GreenhouseJobListResponse.class);
        } catch (RestClientException e) {
            log.warn("Greenhouse API 호출 실패: board={}", board, e);
            throw new BusinessException(ErrorCode.GREENHOUSE_API_CALL_FAILED_EXCEPTION);
        }
    }
}
