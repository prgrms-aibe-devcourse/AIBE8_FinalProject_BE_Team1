package grep.teum.domain.chat.dto.response;

import java.time.LocalDateTime;

// hidden이 true면 신고로 가린 메시지라서 content에 원래 내용 대신 안내 문구가 들어간다
public record ChatMessageResponse(Long id, String nickname, String content, boolean hidden, LocalDateTime createdAt) {}
