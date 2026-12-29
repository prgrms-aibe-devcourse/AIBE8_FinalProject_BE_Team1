package grep.teum.domain.community.controller;

import grep.teum.domain.community.service.CommentService;
import grep.teum.domain.community.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class CommunityAdminController implements CommunityAdminControllerDocs {

    private final PostService postService;
    private final CommentService commentService;

    @Override
    @PutMapping("/posts/{postId}/notice")
    public ResponseEntity<Void> changeNotice(@PathVariable Long postId) {
        postService.changeNotice(postId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @DeleteMapping("/posts/{postId}/notice")
    public ResponseEntity<Void> removeNotice(@PathVariable Long postId) {
        postService.removeNotice(postId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> deletePost(@PathVariable Long postId) {
        postService.deletePostByAdmin(postId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(@PathVariable Long commentId) {
        commentService.deleteCommentByAdmin(commentId);
        return ResponseEntity.noContent().build();
    }
}
