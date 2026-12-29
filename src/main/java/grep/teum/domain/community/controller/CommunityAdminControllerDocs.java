package grep.teum.domain.community.controller;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

public interface CommunityAdminControllerDocs {

    @Operation(
            summary = "글을 공지로 고정",
            description =
                    "공지는 하나뿐이라 앞서 고정한 글은 일반 글이 된다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION, 없는 글은 404 POST_NOT_FOUND_EXCEPTION")
    ResponseEntity<Void> changeNotice(Long postId);

    @Operation(
            summary = "공지 고정 풀기",
            description =
                    "글은 일반 글로 남는다. 고정하지 않은 글이어도 실패하지 않는다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION, 없는 글은 404 POST_NOT_FOUND_EXCEPTION")
    ResponseEntity<Void> removeNotice(Long postId);

    @Operation(
            summary = "관리자가 글 지우기",
            description =
                    "누가 쓴 글이든 지운다. 댓글과 좋아요도 함께 사라진다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION, 없는 글은 404 POST_NOT_FOUND_EXCEPTION")
    ResponseEntity<Void> deletePost(Long postId);

    @Operation(
            summary = "관리자가 댓글 지우기",
            description =
                    "누가 쓴 댓글이든 지운다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION, 없는 댓글은 404 COMMENT_NOT_FOUND_EXCEPTION")
    ResponseEntity<Void> deleteComment(Long commentId);
}
