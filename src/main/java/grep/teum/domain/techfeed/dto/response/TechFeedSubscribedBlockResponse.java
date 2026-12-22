package grep.teum.domain.techfeed.dto.response;

import java.util.List;

/**
 * 구독한 키워드 하나의 블록. 그 키워드가 붙은 글 전체 수와 최신 글 몇 개다.
 */
public record TechFeedSubscribedBlockResponse(
        Long keywordId, String word, long totalCount, List<TechFeedArticleResponse> articles) {}
