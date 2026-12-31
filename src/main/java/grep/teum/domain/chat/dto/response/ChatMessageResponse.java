package grep.teum.domain.chat.dto.response;

import java.time.LocalDateTime;

// hidden이 true면 신고로 가린 메시지라서 content에 원래 내용 대신 안내 문구가 들어간다
// mine이 true면 조회한 회원이 쓴 메시지다
public record ChatMessageResponse(
        Long id, String nickname, String content, boolean hidden, boolean mine, LocalDateTime createdAt) {

    public ChatMessageResponse withoutMine() {
        return new ChatMessageResponse(id, nickname, content, hidden, false, createdAt);
    }
}
