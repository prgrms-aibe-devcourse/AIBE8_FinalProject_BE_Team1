package grep.teum.domain.community.controller;

import grep.teum.domain.community.dto.response.PostLikeResponse;
import grep.teum.domain.community.service.PostLikeService;
import grep.teum.global.security.LoginMember;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/posts/{postId}/likes")
public class PostLikeController implements PostLikeControllerDocs {

    private final PostLikeService postLikeService;

    @Override
    @PostMapping
    public ResponseEntity<PostLikeResponse> createLike(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long postId) {
        return ResponseEntity.ok(postLikeService.createLike(loginMember.memberId(), postId));
    }

    @Override
    @DeleteMapping
    public ResponseEntity<PostLikeResponse> deleteLike(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long postId) {
        return ResponseEntity.ok(postLikeService.deleteLike(loginMember.memberId(), postId));
    }
}
