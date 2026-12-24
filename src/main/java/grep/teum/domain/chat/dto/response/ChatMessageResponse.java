package grep.teum.domain.chat.dto.response;

import java.time.LocalDateTime;

public record ChatMessageResponse(Long id, String nickname, String content, LocalDateTime createdAt) {}
