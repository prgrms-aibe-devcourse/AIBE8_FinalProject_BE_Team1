package grep.teum.domain.chat.mapper;

import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import grep.teum.domain.chat.entity.ChatMessage;
import java.util.List;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ChatMessageMapper {

    String HIDDEN_CONTENT = "가려진 메시지입니다";

    @Mapping(target = "content", expression = "java(message.isHidden() ? HIDDEN_CONTENT : message.getContent())")
    @Mapping(target = "mine", expression = "java(message.getMemberId().equals(viewerId))")
    ChatMessageResponse toResponse(ChatMessage message, @Context Long viewerId);

    List<ChatMessageResponse> toResponses(List<ChatMessage> messages, @Context Long viewerId);
}
