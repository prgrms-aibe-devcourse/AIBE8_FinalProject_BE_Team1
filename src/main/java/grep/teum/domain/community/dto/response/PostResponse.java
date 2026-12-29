package grep.teum.domain.community.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public record PostResponse(
        Long postId,
        String title,
        String content,
        String sourceUrl,
        AuthorResponse author,
        int viewCount,
        long commentCount,
        long likeCount,
        boolean isLiked,
        boolean isMine,
        boolean isNotice,
        List<PostImageResponse> images,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
