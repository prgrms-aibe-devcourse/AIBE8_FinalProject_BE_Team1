package grep.teum.domain.community.dto.response;

import java.time.LocalDateTime;

public record CommentResponse(
        Long commentId,
        String content,
        AuthorResponse author,
        boolean isMine,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
