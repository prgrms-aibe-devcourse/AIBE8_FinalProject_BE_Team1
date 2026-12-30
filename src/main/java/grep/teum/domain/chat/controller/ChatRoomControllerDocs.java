package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.request.ChatReadRequest;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.chat.dto.response.ChatRoomResponse;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import org.springframework.http.ResponseEntity;

public interface ChatRoomControllerDocs {

    @Operation(
            summary = "내 1:1 대화방 목록과 안 읽은 메시지 수",
            description = "최근에 메시지가 오간 방이 먼저 온다. memberId와 nickname은 상대 회원이다. "
                    + "친구를 끊은 상대의 방도 나온다. 탈퇴한 상대는 nickname이 null이다. "
                    + "다시 친구가 되면 새 대화방이 생겨 같은 상대가 여러 번 나올 수 있다. active가 false면 지난 대화만 볼 수 있다. "
                    + "lastMessage는 그 방의 마지막 메시지다")
    ResponseEntity<List<ChatRoomResponse>> getRooms(LoginMember loginMember);

    @Operation(
            summary = "대화방 번호로 1:1 대화 조회",
            description = "최신 메시지부터 50개씩 준다. 한 페이지 안에서는 오래된 메시지가 먼저 온다. hidden이 true면 가려진 메시지다. "
                    + "없거나 내가 없는 대화방이면 404 CHAT_ROOM_NOT_FOUND_EXCEPTION을 준다")
    ResponseEntity<CursorResponse<ChatRoomMessageResponse>> getRoomMessages(
            LoginMember loginMember,
            @Parameter(description = "대화방 id. 대화방 목록의 roomId") Long roomId,
            @Parameter(description = "첫 페이지는 비운다. 이전 메시지는 응답의 nextCursor") Long cursor);

    @Operation(
            summary = "대화방 번호로 1:1 대화 읽음 처리",
            description = "messageId까지 읽은 것으로 저장한다. 전에 읽은 위치보다 앞이면 바뀌지 않는다. "
                    + "없거나 내가 없는 대화방이면 404 CHAT_ROOM_NOT_FOUND_EXCEPTION을 준다")
    ResponseEntity<Void> markRoomAsRead(
            LoginMember loginMember,
            @Parameter(description = "대화방 id. 대화방 목록의 roomId") Long roomId,
            ChatReadRequest request);

    @Operation(
            summary = "대화방 번호로 1:1 채팅방 나가기",
            description = "그 대화방만 내 목록에서 사라진다. 같은 상대의 다른 대화방은 그대로다. "
                    + "없거나 내가 없는 대화방이면 404 CHAT_ROOM_NOT_FOUND_EXCEPTION을 준다")
    ResponseEntity<Void> leaveRoomById(
            LoginMember loginMember, @Parameter(description = "대화방 id. 대화방 목록의 roomId") Long roomId);

    @Operation(
            summary = "1:1 대화 읽음 처리 (상대와의 가장 최근 대화방)",
            description = "messageId까지 읽은 것으로 저장한다. 전에 읽은 위치보다 앞이면 바뀌지 않는다. " + "대화방이 없어도 204를 준다. 상대에게는 알리지 않는다")
    ResponseEntity<Void> markAsRead(
            LoginMember loginMember, @Parameter(description = "상대 회원 id") Long memberId, ChatReadRequest request);

    @Operation(
            summary = "1:1 채팅방 나가기 (상대와의 가장 최근 대화방)",
            description = "내 목록과 조회에서 지난 대화가 사라진다. 상대에게는 그대로 남는다. 새 메시지가 오면 방이 다시 나타나고 그 메시지부터 보인다. "
                    + "두 사람이 모두 나가면 대화방과 메시지를 지운다. 대화방이 없어도 204를 준다")
    ResponseEntity<Void> leaveRoom(LoginMember loginMember, @Parameter(description = "상대 회원 id") Long memberId);

    @Operation(
            summary = "친구와 1:1 대화 조회 (상대와의 가장 최근 대화방)",
            description = "최신 메시지부터 50개씩 준다. 한 페이지 안에서는 오래된 메시지가 먼저 온다. hidden이 true면 가려진 메시지다. "
                    + "대화방이 없으면 빈 목록을 준다. 친구를 끊어도 지난 대화는 볼 수 있다")
    ResponseEntity<CursorResponse<ChatRoomMessageResponse>> getMessages(
            LoginMember loginMember,
            @Parameter(description = "상대 회원 id") Long memberId,
            @Parameter(description = "첫 페이지는 비운다. 이전 메시지는 응답의 nextCursor") Long cursor);

    @Operation(
            summary = "친구에게 1:1 메시지 보내기",
            description =
                    "첫 메시지를 보내면 대화방이 생긴다. 친구를 끊었다가 다시 친구가 되면 새 대화방이 생긴다. 공백만 있거나 300자를 넘으면 400을 준다. "
                            + "친구가 아니면 403 NOT_FRIEND_EXCEPTION을 주고 탈퇴한 친구면 404 MEMBER_NOT_FOUND_EXCEPTION을 준다. 채팅이 금지된 동안에는 403 CHAT_SUSPENDED_EXCEPTION과 errors.suspendedUntil을 준다")
    ResponseEntity<ChatRoomMessageResponse> createMessage(
            LoginMember loginMember,
            @Parameter(description = "친구의 회원 id. 친구 목록의 memberId") Long memberId,
            ChatMessageRequest request);
}
