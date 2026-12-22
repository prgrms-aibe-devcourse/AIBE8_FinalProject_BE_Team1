package grep.teum.domain.news.dto.response;

import java.util.List;

public record NewsSubscribedBlockResponse(Long keywordId, String word, long totalCount, List<NewsResponse> articles) {}
