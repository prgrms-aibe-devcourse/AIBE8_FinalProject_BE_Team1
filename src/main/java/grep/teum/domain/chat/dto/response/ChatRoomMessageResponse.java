package grep.teum.domain.chat.dto.response;

import java.time.LocalDateTime;

public record ChatRoomMessageResponse(
        Long id,
        Long roomId,
        Long senderId,
        Long receiverId,
        String nickname,
        String content,
        LocalDateTime createdAt) {}
