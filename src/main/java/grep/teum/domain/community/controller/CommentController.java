package grep.teum.domain.community.controller;

import grep.teum.domain.community.dto.request.CommentRequest;
import grep.teum.domain.community.dto.response.CommentResponse;
import grep.teum.domain.community.service.CommentService;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class CommentController implements CommentControllerDocs {

    private final CommentService commentService;

    @Override
    @GetMapping("/public/posts/{postId}/comments")
    public ResponseEntity<CursorResponse<CommentResponse>> getComments(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long postId,
            @RequestParam(required = false) Long cursor) {
        // 공개 주소는 로그인하지 않아도 부를 수 있어 loginMember가 null일 수 있다
        Long viewerId = loginMember == null ? null : loginMember.memberId();
        return ResponseEntity.ok(commentService.getComments(viewerId, postId, cursor));
    }

    @Override
    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<CommentResponse> createComment(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long postId,
            @Valid @RequestBody CommentRequest request) {
        CommentResponse response = commentService.createComment(loginMember.memberId(), postId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Override
    @PatchMapping("/comments/{commentId}")
    public ResponseEntity<CommentResponse> updateComment(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long commentId,
            @Valid @RequestBody CommentRequest request) {
        return ResponseEntity.ok(commentService.updateComment(loginMember.memberId(), commentId, request));
    }

    @Override
    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long commentId) {
        commentService.deleteComment(loginMember.memberId(), commentId);
        return ResponseEntity.noContent().build();
    }
}
