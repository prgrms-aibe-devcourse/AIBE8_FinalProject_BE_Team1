package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import grep.teum.domain.chat.dto.response.ChatNicknameResponse;
import grep.teum.domain.chat.service.ChatMessageService;
import grep.teum.domain.chat.service.ChatNicknameService;
import grep.teum.domain.chat.service.ChatSanctionService;
import grep.teum.domain.report.dto.response.SanctionResponse;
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
    private final ChatNicknameService chatNicknameService;
    private final ChatSanctionService chatSanctionService;
    private final ChatWebSocketHandler chatWebSocketHandler;

    @Override
    @GetMapping("/public/chat/messages")
    public ResponseEntity<CursorResponse<ChatMessageResponse>> getMessages(
            @AuthenticationPrincipal LoginMember loginMember, @RequestParam(required = false) Long cursor) {
        Long viewerId = loginMember == null ? null : loginMember.memberId();
        CursorResponse<ChatMessageResponse> response = chatMessageService.getMessages(viewerId, cursor);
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

    @Override
    @GetMapping("/chat/nicknames/me")
    public ResponseEntity<ChatNicknameResponse> getMyNickname(@AuthenticationPrincipal LoginMember loginMember) {
        ChatNicknameResponse response = chatNicknameService.getTodayNickname(loginMember.memberId());
        return ResponseEntity.ok(response);
    }

    @Override
    @GetMapping("/chat/sanctions/me")
    public ResponseEntity<SanctionResponse> getMySanction(@AuthenticationPrincipal LoginMember loginMember) {
        SanctionResponse response = chatSanctionService.getMySanction(loginMember.memberId());
        return ResponseEntity.ok(response);
    }
}
