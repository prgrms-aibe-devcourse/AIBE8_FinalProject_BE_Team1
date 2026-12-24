package grep.teum.domain.block.controller;

import grep.teum.domain.block.dto.request.MemberBlockRequest;
import grep.teum.domain.block.dto.response.BlockedMemberResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.ResponseEntity;

/**
 * MemberBlockController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface MemberBlockControllerDocs {

    @Operation(summary = "내 차단 목록", description = "내가 차단한 회원만 최근에 차단한 순서로. 나를 차단한 회원은 나오지 않고, 탈퇴한 회원은 뺀다")
    ResponseEntity<List<BlockedMemberResponse>> getBlockedMembers(LoginMember loginMember);

    @Operation(
            summary = "회원 차단",
            description = "새로 차단하면 201, 이미 차단한 회원이면 200. 본문은 없다. 친구였다면 친구도 끊긴다. "
                    + "나 자신이면 400 SELF_BLOCK_EXCEPTION, 없거나 탈퇴한 회원이면 404 MEMBER_NOT_FOUND_EXCEPTION")
    ResponseEntity<Void> createBlock(LoginMember loginMember, MemberBlockRequest request);

    @Operation(summary = "차단 풀기", description = "내가 한 차단만 푼다. 차단하지 않은 회원이어도 204")
    ResponseEntity<Void> deleteBlock(LoginMember loginMember, Long memberId);
}
