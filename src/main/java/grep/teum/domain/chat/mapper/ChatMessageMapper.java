package grep.teum.domain.chat.mapper;

import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import grep.teum.domain.chat.entity.ChatMessage;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ChatMessageMapper {

    ChatMessageResponse toResponse(ChatMessage message);

    List<ChatMessageResponse> toResponses(List<ChatMessage> messages);
}
