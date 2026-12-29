package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.ResponseEntity;

public interface ChatRoomControllerDocs {

    @Operation(
            summary = "친구와 1:1 대화 조회",
            description = "최신 메시지부터 50개씩 준다. 한 페이지 안에서는 오래된 메시지가 먼저 온다. " + "대화방이 없으면 빈 목록을 준다. 친구를 끊어도 지난 대화는 볼 수 있다")
    ResponseEntity<CursorResponse<ChatRoomMessageResponse>> getMessages(
            LoginMember loginMember,
            @Parameter(description = "상대 회원 id") Long memberId,
            @Parameter(description = "첫 페이지는 비운다. 이전 메시지는 응답의 nextCursor") Long cursor);

    @Operation(
            summary = "친구에게 1:1 메시지 보내기",
            description = "첫 메시지를 보내면 대화방이 생긴다. 공백만 있거나 300자를 넘으면 400을 준다. "
                    + "친구가 아니면 403 NOT_FRIEND_EXCEPTION을 주고 탈퇴한 친구면 404 MEMBER_NOT_FOUND_EXCEPTION을 준다")
    ResponseEntity<ChatRoomMessageResponse> createMessage(
            LoginMember loginMember,
            @Parameter(description = "친구의 회원 id. 친구 목록의 memberId") Long memberId,
            ChatMessageRequest request);
}
