package grep.teum.domain.chat.service;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import grep.teum.domain.chat.entity.ChatMessage;
import grep.teum.domain.chat.mapper.ChatMessageMapper;
import grep.teum.domain.chat.repository.ChatMessageRepository;
import grep.teum.domain.community.validation.ProfanityChecker;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatMessageService {

    private static final int PAGE_SIZE = 50;
    private static final int MAX_MESSAGES_PER_WINDOW = 5;
    private static final int RATE_LIMIT_WINDOW_SECONDS = 5;
    private static final ZoneId KOREA_ZONE = ZoneId.of("Asia/Seoul");

    private final ChatMessageRepository chatMessageRepository;
    private final ChatNicknameService chatNicknameService;
    private final ChatMessageMapper chatMessageMapper;
    private final ProfanityChecker profanityChecker;

    public CursorResponse<ChatMessageResponse> getMessages(Long cursor) {
        long beforeId = cursor == null ? Long.MAX_VALUE : cursor;
        List<ChatMessage> found =
                chatMessageRepository.findAllByIdLessThanOrderByIdDesc(beforeId, Limit.of(PAGE_SIZE + 1));
        if (found.isEmpty()) return CursorResponse.empty();

        List<ChatMessage> messages = found.stream().limit(PAGE_SIZE).toList().reversed();
        String nextCursor = String.valueOf(messages.getFirst().getId());
        return CursorResponse.of(chatMessageMapper.toResponses(messages), nextCursor, found.size() > PAGE_SIZE);
    }

    // READ_COMMITTED: 잠금을 기다리는 동안 다른 요청이 저장한 메시지도 도배 개수에 세야 한다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatMessageResponse createMessage(Long memberId, ChatMessageRequest request) {
        String nickname = chatNicknameService.getNicknameForUpdate(memberId, LocalDate.now(KOREA_ZONE));
        validateSendRate(memberId);
        String maskedContent = profanityChecker.maskProfanity(request.getContent());
        ChatMessage message = chatMessageRepository.save(new ChatMessage(memberId, nickname, maskedContent));
        return chatMessageMapper.toResponse(message);
    }

    @Transactional
    public int deleteMessagesCreatedBefore(LocalDateTime cutoff) {
        return chatMessageRepository.deleteAllCreatedBefore(cutoff);
    }

    private void validateSendRate(Long memberId) {
        LocalDateTime windowStart = LocalDateTime.now().minusSeconds(RATE_LIMIT_WINDOW_SECONDS);
        long sentCount = chatMessageRepository.countByMemberIdAndCreatedAtAfter(memberId, windowStart);
        if (sentCount >= MAX_MESSAGES_PER_WINDOW) {
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_TOO_FREQUENT_EXCEPTION);
        }
    }
}
