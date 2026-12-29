package grep.teum.domain.community.dto.response;

import java.time.LocalDateTime;

public record PostSummaryResponse(
        Long postId,
        String title,
        AuthorResponse author,
        int viewCount,
        long commentCount,
        long likeCount,
        boolean isNotice,
        LocalDateTime createdAt) {}
