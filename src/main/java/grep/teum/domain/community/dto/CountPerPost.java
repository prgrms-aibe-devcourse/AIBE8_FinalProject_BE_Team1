package grep.teum.domain.community.dto;

// 글 하나에 달린 댓글이나 좋아요 수. 하나도 없는 글은 결과에 나오지 않는다
public record CountPerPost(Long postId, long count) {}
