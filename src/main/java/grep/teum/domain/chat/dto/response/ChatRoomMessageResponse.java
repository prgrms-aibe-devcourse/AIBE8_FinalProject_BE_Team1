package grep.teum.domain.chat.dto.response;

import java.time.LocalDateTime;

public record ChatRoomMessageResponse(
        Long id, Long senderId, String nickname, String content, LocalDateTime createdAt) {}
