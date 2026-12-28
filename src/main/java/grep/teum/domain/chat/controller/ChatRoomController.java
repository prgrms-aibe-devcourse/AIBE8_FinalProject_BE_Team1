package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.chat.service.ChatRoomService;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/chat/friends/{memberId}/messages")
public class ChatRoomController implements ChatRoomControllerDocs {

    private final ChatRoomService chatRoomService;

    @Override
    @PostMapping
    public ResponseEntity<ChatRoomMessageResponse> createMessage(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long memberId,
            @Valid @RequestBody ChatMessageRequest request) {
        ChatRoomMessageResponse response = chatRoomService.createMessage(loginMember.memberId(), memberId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
