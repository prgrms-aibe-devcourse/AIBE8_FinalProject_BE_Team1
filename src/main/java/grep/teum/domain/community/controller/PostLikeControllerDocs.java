package grep.teum.domain.community.controller;

import grep.teum.domain.community.dto.response.PostLikeResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

public interface PostLikeControllerDocs {

    @Operation(
            summary = "자유게시판 글 좋아요 누르기",
            description = "이미 눌렀어도 에러 없이 지금 좋아요 수를 준다. 글이 없거나 차단한 사이인 회원의 글이면 404 POST_NOT_FOUND_EXCEPTION을 준다")
    ResponseEntity<PostLikeResponse> createLike(LoginMember loginMember, Long postId);

    @Operation(
            summary = "자유게시판 글 좋아요 취소",
            description = "누르지 않았어도 에러 없이 지금 좋아요 수를 준다. 글이 없거나 차단한 사이인 회원의 글이면 404 POST_NOT_FOUND_EXCEPTION을 준다")
    ResponseEntity<PostLikeResponse> deleteLike(LoginMember loginMember, Long postId);
}
