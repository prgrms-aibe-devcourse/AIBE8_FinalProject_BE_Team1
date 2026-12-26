package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import grep.teum.domain.chat.service.ChatMessageService;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class ChatController implements ChatControllerDocs {

    private final ChatMessageService chatMessageService;
    private final ChatWebSocketHandler chatWebSocketHandler;

    @Override
    @GetMapping("/public/chat/messages")
    public ResponseEntity<CursorResponse<ChatMessageResponse>> getMessages(
            @RequestParam(required = false) Long cursor) {
        CursorResponse<ChatMessageResponse> response = chatMessageService.getMessages(cursor);
        return ResponseEntity.ok(response);
    }

    @Override
    @PostMapping("/chat/messages")
    public ResponseEntity<ChatMessageResponse> createMessage(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody ChatMessageRequest request) {
        ChatMessageResponse response = chatMessageService.createMessage(loginMember.memberId(), request);
        chatWebSocketHandler.broadcast(response);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
