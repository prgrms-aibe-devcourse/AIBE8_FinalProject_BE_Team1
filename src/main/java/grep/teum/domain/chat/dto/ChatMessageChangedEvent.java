package grep.teum.domain.chat.dto;

import grep.teum.domain.chat.dto.response.ChatMessageResponse;

public record ChatMessageChangedEvent(ChatMessageResponse message) {}
