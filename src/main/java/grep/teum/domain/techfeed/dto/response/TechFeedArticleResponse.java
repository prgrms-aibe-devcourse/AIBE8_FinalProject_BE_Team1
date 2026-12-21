package grep.teum.domain.techfeed.dto.response;

import grep.teum.domain.techfeed.enums.TechFeedSource;
import java.time.LocalDateTime;

/**
 * 구독한 글 모아 보기의 글 하나. HN · GeekNews 글을 같은 모양으로 담는다.
 */
public record TechFeedArticleResponse(
        TechFeedSource source, String title, String link, String discussionLink, LocalDateTime postedAt) {}
