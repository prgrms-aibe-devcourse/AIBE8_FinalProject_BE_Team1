package grep.teum.domain.friend.controller;

import grep.teum.domain.friend.dto.request.FriendCreateRequest;
import grep.teum.domain.friend.dto.response.FriendProfileResponse;
import grep.teum.domain.friend.dto.response.FriendResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.ResponseEntity;

/**
 * FriendController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface FriendControllerDocs {

    @Operation(summary = "내 친구 목록", description = "최근에 친구가 된 순서로. 탈퇴한 회원은 뺀다")
    ResponseEntity<List<FriendResponse>> getFriends(LoginMember loginMember);

    @Operation(
            summary = "친구 코드로 프로필 조회",
            description = "추가하기 전에 상대를 확인한다. 없는 코드·탈퇴한 회원·차단 관계면 404 FRIEND_CODE_NOT_FOUND_EXCEPTION, "
                    + "내 코드면 400 OWN_FRIEND_CODE_EXCEPTION, 이미 친구면 409 ALREADY_FRIEND_EXCEPTION")
    ResponseEntity<FriendProfileResponse> getFriendProfile(LoginMember loginMember, String friendCode);

    @Operation(summary = "친구 추가", description = "수락 없이 바로 친구가 되고 201. 본문은 없다. 거절하는 경우는 프로필 조회와 같다")
    ResponseEntity<Void> createFriend(LoginMember loginMember, FriendCreateRequest request);

    @Operation(summary = "친구 삭제", description = "양쪽 목록에서 사라진다. 친구가 아닌 회원이어도 204")
    ResponseEntity<Void> deleteFriend(LoginMember loginMember, Long memberId);
}
