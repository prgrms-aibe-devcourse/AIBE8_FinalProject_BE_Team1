package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.request.ChatReadRequest;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.chat.dto.response.ChatRoomResponse;
import grep.teum.domain.chat.service.ChatRoomService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/chat")
public class ChatRoomController implements ChatRoomControllerDocs {

    private final ChatRoomService chatRoomService;
    private final FriendChatWebSocketHandler friendChatWebSocketHandler;

    @Override
    @GetMapping("/rooms")
    public ResponseEntity<List<ChatRoomResponse>> getRooms(@AuthenticationPrincipal LoginMember loginMember) {
        List<ChatRoomResponse> response = chatRoomService.getRooms(loginMember.memberId());
        return ResponseEntity.ok(response);
    }

    @Override
    @GetMapping("/rooms/{roomId}/messages")
    public ResponseEntity<CursorResponse<ChatRoomMessageResponse>> getRoomMessages(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long roomId,
            @RequestParam(required = false) Long cursor) {
        CursorResponse<ChatRoomMessageResponse> response =
                chatRoomService.getRoomMessages(loginMember.memberId(), roomId, cursor);
        return ResponseEntity.ok(response);
    }

    @Override
    @PutMapping("/rooms/{roomId}/read")
    public ResponseEntity<Void> markRoomAsRead(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long roomId,
            @Valid @RequestBody ChatReadRequest request) {
        chatRoomService.markRoomAsRead(loginMember.memberId(), roomId, request.getMessageId());
        return ResponseEntity.noContent().build();
    }

    @Override
    @DeleteMapping("/rooms/{roomId}")
    public ResponseEntity<Void> leaveRoomById(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long roomId) {
        chatRoomService.leaveRoomById(loginMember.memberId(), roomId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @PutMapping("/friends/{memberId}/read")
    public ResponseEntity<Void> markAsRead(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long memberId,
            @Valid @RequestBody ChatReadRequest request) {
        chatRoomService.markAsRead(loginMember.memberId(), memberId, request.getMessageId());
        return ResponseEntity.noContent().build();
    }

    @Override
    @DeleteMapping("/friends/{memberId}/room")
    public ResponseEntity<Void> leaveRoom(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long memberId) {
        chatRoomService.leaveRoom(loginMember.memberId(), memberId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @GetMapping("/friends/{memberId}/messages")
    public ResponseEntity<CursorResponse<ChatRoomMessageResponse>> getMessages(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long memberId,
            @RequestParam(required = false) Long cursor) {
        CursorResponse<ChatRoomMessageResponse> response =
                chatRoomService.getMessages(loginMember.memberId(), memberId, cursor);
        return ResponseEntity.ok(response);
    }

    @Override
    @PostMapping("/friends/{memberId}/messages")
    public ResponseEntity<ChatRoomMessageResponse> createMessage(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long memberId,
            @Valid @RequestBody ChatMessageRequest request) {
        ChatRoomMessageResponse response = chatRoomService.createMessage(loginMember.memberId(), memberId, request);
        friendChatWebSocketHandler.sendToParticipants(response);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
