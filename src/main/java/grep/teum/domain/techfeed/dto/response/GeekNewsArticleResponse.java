package grep.teum.domain.techfeed.dto.response;

import java.time.LocalDateTime;

/**
 * GeekNews 목록의 글 하나. 프론트가 뉴스 기사와 같은 모양으로 그리므로 칸을 맞춘다. content는 요약이다.
 */
public record GeekNewsArticleResponse(
        Long id, String title, String content, String link, String source, LocalDateTime date) {}
