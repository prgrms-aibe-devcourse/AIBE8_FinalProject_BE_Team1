package grep.teum.domain.job.service;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 공고를 가져올 회사 목록. 키는 Greenhouse 보드 이름(채용 페이지 주소에 나온다), 값은 화면에 보여 줄 회사 이름이다.
 */
@ConfigurationProperties(prefix = "teum.job.greenhouse")
public record GreenhouseProperties(Map<String, String> companies) {

    public GreenhouseProperties {
        companies = companies == null ? Map.of() : companies;
    }
}
