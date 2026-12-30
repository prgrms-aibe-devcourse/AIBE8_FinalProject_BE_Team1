package grep.teum.domain.chat.dto.response;

import java.time.LocalDateTime;

// hidden이 true면 관리자가 가린 메시지라서 content에 원래 내용 대신 안내 문구가 들어간다
public record ChatRoomMessageResponse(
        Long id,
        Long roomId,
        Long senderId,
        Long receiverId,
        String nickname,
        String content,
        boolean hidden,
        LocalDateTime createdAt) {}
