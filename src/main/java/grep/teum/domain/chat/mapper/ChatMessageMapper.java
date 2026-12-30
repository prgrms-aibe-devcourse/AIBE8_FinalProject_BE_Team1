package grep.teum.domain.chat.mapper;

import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import grep.teum.domain.chat.entity.ChatMessage;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ChatMessageMapper {

    String HIDDEN_CONTENT = "가려진 메시지입니다";

    @Mapping(target = "content", expression = "java(message.isHidden() ? HIDDEN_CONTENT : message.getContent())")
    ChatMessageResponse toResponse(ChatMessage message);

    List<ChatMessageResponse> toResponses(List<ChatMessage> messages);
}
