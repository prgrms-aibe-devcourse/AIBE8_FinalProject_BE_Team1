package grep.teum.domain.community.controller;

import grep.teum.domain.community.dto.request.CommentRequest;
import grep.teum.domain.community.dto.response.CommentResponse;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;

public interface CommentControllerDocs {

    @Operation(
            summary = "자유게시판 댓글 목록",
            description =
                    "오래된 댓글부터 20개씩 준다. 글이 없거나 차단한 사이인 회원의 글이면 404 POST_NOT_FOUND_EXCEPTION을 준다. 로그인했으면 차단한 사이인 회원의 댓글은 뺀다")
    @SecurityRequirements
    ResponseEntity<CursorResponse<CommentResponse>> getComments(
            LoginMember loginMember,
            Long postId,
            @Parameter(description = "첫 페이지는 비운다. 다음 페이지는 응답의 nextCursor") Long cursor);

    @Operation(
            summary = "자유게시판 댓글 쓰기",
            description =
                    "500자까지다. 욕설이 있으면 400 PROFANITY_EXCEPTION, 글쓰기가 정지된 회원이면 403 WRITING_SUSPENDED_EXCEPTION과 errors.suspendedUntil, 글이 없거나 차단한 사이인 회원의 글이면 404 POST_NOT_FOUND_EXCEPTION을 준다")
    ResponseEntity<CommentResponse> createComment(LoginMember loginMember, Long postId, CommentRequest request);

    @Operation(summary = "자유게시판 댓글 고치기", description = "작성자만 할 수 있고(아니면 403), 글쓰기가 정지된 동안에는 할 수 없다")
    ResponseEntity<CommentResponse> updateComment(LoginMember loginMember, Long commentId, CommentRequest request);

    @Operation(summary = "자유게시판 댓글 지우기", description = "작성자만 할 수 있다(아니면 403). 지운 댓글은 되돌릴 수 없다")
    ResponseEntity<Void> deleteComment(LoginMember loginMember, Long commentId);
}
