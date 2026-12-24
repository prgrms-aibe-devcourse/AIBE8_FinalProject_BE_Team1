package grep.teum.domain.news.dto.newsdata;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record NewsDataResponse(
        String status,
        @JsonProperty("total_results") Integer totalResults,
        List<NewsDataArticle> results,
        @JsonProperty("next_page") String nextPage) {}
