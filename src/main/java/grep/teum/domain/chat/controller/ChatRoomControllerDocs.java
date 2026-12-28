package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.ResponseEntity;

public interface ChatRoomControllerDocs {

    @Operation(
            summary = "친구에게 1:1 메시지 보내기",
            description = "첫 메시지를 보내면 대화방이 생긴다. 공백만 있거나 300자를 넘으면 400을 준다. "
                    + "친구가 아니면 403 NOT_FRIEND_EXCEPTION을 주고 탈퇴한 친구면 404 MEMBER_NOT_FOUND_EXCEPTION을 준다")
    ResponseEntity<ChatRoomMessageResponse> createMessage(
            LoginMember loginMember,
            @Parameter(description = "친구의 회원 id. 친구 목록의 memberId") Long memberId,
            ChatMessageRequest request);
}
