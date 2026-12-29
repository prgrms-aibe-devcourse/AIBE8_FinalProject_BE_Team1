package grep.teum.domain.community.controller;

import grep.teum.domain.community.dto.request.PostRequest;
import grep.teum.domain.community.dto.response.PostResponse;
import grep.teum.domain.community.dto.response.PostSummaryResponse;
import grep.teum.domain.community.service.PostService;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import java.util.List;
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
public class PostController implements PostControllerDocs {

    private final PostService postService;

    @Override
    @GetMapping("/public/posts")
    public ResponseEntity<CursorResponse<PostSummaryResponse>> getPosts(
            @AuthenticationPrincipal LoginMember loginMember,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(required = false) Long cursor) {
        return ResponseEntity.ok(postService.getPosts(toMemberId(loginMember), keyword, cursor));
    }

    @Override
    @GetMapping("/public/posts/notices")
    public ResponseEntity<List<PostSummaryResponse>> getNotices(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(postService.getNotices(toMemberId(loginMember)));
    }

    @Override
    @GetMapping("/public/posts/{postId}")
    public ResponseEntity<PostResponse> viewPost(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long postId) {
        return ResponseEntity.ok(postService.viewPost(toMemberId(loginMember), postId));
    }

    @Override
    @PostMapping("/posts")
    public ResponseEntity<PostResponse> createPost(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody PostRequest request) {
        PostResponse response = postService.createPost(loginMember.memberId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Override
    @PatchMapping("/posts/{postId}")
    public ResponseEntity<PostResponse> updatePost(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long postId,
            @Valid @RequestBody PostRequest request) {
        return ResponseEntity.ok(postService.updatePost(loginMember.memberId(), postId, request));
    }

    @Override
    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<Void> deletePost(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long postId) {
        postService.deletePost(loginMember.memberId(), postId);
        return ResponseEntity.noContent().build();
    }

    // 공개 주소는 로그인하지 않아도 부를 수 있어 loginMember가 null일 수 있다
    private static Long toMemberId(LoginMember loginMember) {
        return loginMember == null ? null : loginMember.memberId();
    }
}
