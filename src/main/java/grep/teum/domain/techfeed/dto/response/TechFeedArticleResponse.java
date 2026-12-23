package grep.teum.domain.techfeed.dto.response;

import java.time.LocalDateTime;

/**
 * 구독한 키워드의 글 하나. HN · GeekNews 글을 같은 모양으로 담는다.
 * source는 출처 이름이고, id는 출처마다 따로 매겨진다. content는 요약이라 HN 글은 null이고, discussionLink는 토론 링크라 GeekNews 글은 null이다.
 */
public record TechFeedArticleResponse(
        String source, Long id, String title, String content, String link, String discussionLink, LocalDateTime date) {}
