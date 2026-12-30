package grep.teum.domain.chat.dto;

// 대화방 하나의 상대 회원 id와 내가 안 읽은 메시지 수
public record ChatRoomUnreadCount(Long roomId, Long friendshipId, Long memberId, long unreadCount) {}
