package grep.teum.domain.job.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Greenhouse 공고 목록 응답에서 쓰는 값만 받는다.
 */
public record GreenhouseJobListResponse(List<Job> jobs) {

    /**
     * 공고 하나.
     *
     * @param content HTML을 한 번 이스케이프한 본문. 기술스택을 찾는 데만 쓰고 저장하지 않는다
     */
    public record Job(
            Long id,
            String title,
            @JsonProperty("absolute_url") String absoluteUrl,
            Location location,
            List<Department> departments,
            String content) {}

    public record Location(String name) {}

    public record Department(String name) {}
}
