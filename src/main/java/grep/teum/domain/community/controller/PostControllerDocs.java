package grep.teum.domain.community.controller;

import grep.teum.domain.community.dto.request.PostRequest;
import grep.teum.domain.community.dto.response.PostResponse;
import grep.teum.domain.community.dto.response.PostSummaryResponse;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import java.util.List;
import org.springframework.http.ResponseEntity;

public interface PostControllerDocs {

    @Operation(
            summary = "자유게시판 글 목록·검색",
            description = "최신 글부터 20개씩 준다. keyword를 넣으면 제목이나 내용에 들어 있는 글만 준다. 로그인했으면 차단한 사이인 회원의 글은 뺀다")
    @SecurityRequirements
    ResponseEntity<CursorResponse<PostSummaryResponse>> getPosts(
            LoginMember loginMember,
            @Parameter(description = "검색어. 비우면 전체 글") String keyword,
            @Parameter(description = "첫 페이지는 비운다. 다음 페이지는 응답의 nextCursor") Long cursor);

    @Operation(summary = "자유게시판 공지 조회", description = "게시판 맨 위에 고정한 글이다. 하나뿐이고, 없으면 빈 배열이다. 글쓴이와 차단한 사이여도 준다")
    @SecurityRequirements
    ResponseEntity<List<PostSummaryResponse>> getNotices(LoginMember loginMember);

    @Operation(
            summary = "자유게시판 글 상세",
            description =
                    "부를 때마다 조회수가 1 늘어난다. 글이 없거나 차단한 사이인 회원의 글이면 404 POST_NOT_FOUND_EXCEPTION을 준다. 로그인하지 않았으면 isLiked는 false다. 탈퇴한 회원의 글은 author.memberId가 null이다")
    @SecurityRequirements
    ResponseEntity<PostResponse> viewPost(LoginMember loginMember, Long postId);

    @Operation(
            summary = "자유게시판 글 쓰기",
            description =
                    "제목 100자, 내용 5000자까지다. sourceUrl은 선택이다. imageIds에는 사진 올리기 API가 준 번호를 보일 순서대로 5개까지 넣는다. 제목이나 내용에 욕설이 있으면 400 PROFANITY_EXCEPTION, 글쓰기가 정지된 회원이면 403 WRITING_SUSPENDED_EXCEPTION과 errors.suspendedUntil을 준다")
    ResponseEntity<PostResponse> createPost(LoginMember loginMember, PostRequest request);

    @Operation(
            summary = "자유게시판 글 고치기",
            description =
                    "작성자만 할 수 있다(아니면 403). 제목·내용·출처 링크·사진 번호를 모두 보낸다. sourceUrl을 빼면 링크가, imageIds에서 뺀 사진은 글에서 지워진다")
    ResponseEntity<PostResponse> updatePost(LoginMember loginMember, Long postId, PostRequest request);

    @Operation(summary = "자유게시판 글 지우기", description = "작성자만 할 수 있다(아니면 403). 댓글과 좋아요도 함께 지워지고 되돌릴 수 없다")
    ResponseEntity<Void> deletePost(LoginMember loginMember, Long postId);
}
