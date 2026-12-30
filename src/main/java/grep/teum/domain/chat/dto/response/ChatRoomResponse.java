package grep.teum.domain.chat.dto.response;

public record ChatRoomResponse(
        Long roomId,
        Long memberId,
        String nickname,
        long unreadCount,
        boolean active,
        ChatRoomMessageResponse lastMessage) {}
