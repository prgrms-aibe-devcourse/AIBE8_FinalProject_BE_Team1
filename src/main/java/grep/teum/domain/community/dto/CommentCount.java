package grep.teum.domain.community.dto;

// 글 하나에 달린 댓글 수. 댓글이 없는 글은 결과에 나오지 않는다
public record CommentCount(Long postId, long count) {}
