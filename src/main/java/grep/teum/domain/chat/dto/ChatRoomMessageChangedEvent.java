package grep.teum.domain.chat.dto;

import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import java.util.Set;

// memberIds는 이 메시지를 볼 수 있는 회원이다. 메시지가 온 뒤에 방을 나간 회원은 빠진다
public record ChatRoomMessageChangedEvent(ChatRoomMessageResponse message, Set<Long> memberIds) {}
