package grep.teum.domain.chat.service;

import grep.teum.domain.chat.dto.ChatMessageChangedEvent;
import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import grep.teum.domain.chat.entity.ChatMessage;
import grep.teum.domain.chat.mapper.ChatMessageMapper;
import grep.teum.domain.chat.repository.ChatMessageRepository;
import grep.teum.domain.community.validation.ProfanityChecker;
import grep.teum.domain.report.enums.ReportTargetType;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatMessageService {

    public static final Duration RETENTION = Duration.ofDays(7);

    private static final int PAGE_SIZE = 50;
    private static final int MAX_MESSAGES_PER_WINDOW = 5;
    private static final int RATE_LIMIT_WINDOW_SECONDS = 5;
    private static final ZoneId KOREA_ZONE = ZoneId.of("Asia/Seoul");

    private final ChatMessageRepository chatMessageRepository;
    private final ChatNicknameService chatNicknameService;
    private final ChatMessageMapper chatMessageMapper;
    private final ProfanityChecker profanityChecker;
    private final ChatSanctionService chatSanctionService;
    private final ApplicationEventPublisher applicationEventPublisher;

    public CursorResponse<ChatMessageResponse> getMessages(Long viewerId, Long cursor) {
        long beforeId = cursor == null ? Long.MAX_VALUE : cursor;
        List<ChatMessage> found =
                chatMessageRepository.findAllByIdLessThanOrderByIdDesc(beforeId, Limit.of(PAGE_SIZE + 1));
        if (found.isEmpty()) return CursorResponse.empty();

        List<ChatMessage> messages = found.stream().limit(PAGE_SIZE).toList().reversed();
        String nextCursor = String.valueOf(messages.getFirst().getId());
        return CursorResponse.of(
                chatMessageMapper.toResponses(messages, viewerId), nextCursor, found.size() > PAGE_SIZE);
    }

    // READ_COMMITTED: 잠금을 기다리는 동안 다른 요청이 저장한 메시지도 도배 개수에 세야 한다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatMessageResponse createMessage(Long memberId, ChatMessageRequest request) {
        chatSanctionService.validateNotSuspended(memberId);
        String nickname = chatNicknameService.getNicknameForUpdate(memberId, LocalDate.now(KOREA_ZONE));
        validateSendRate(memberId);
        String maskedContent = profanityChecker.maskProfanity(request.getContent());
        ChatMessage message = chatMessageRepository.save(new ChatMessage(memberId, nickname, maskedContent));
        return chatMessageMapper.toResponse(message, memberId);
    }

    @Transactional
    public int deleteMessagesCreatedBefore(LocalDateTime cutoff) {
        return chatMessageRepository.deleteAllCreatedBefore(cutoff);
    }

    // 신고할 메시지를 잠그고 가져온다. 잠금이 첫 조회여야 하므로 트랜잭션에서 가장 먼저 부른다
    @Transactional
    public ChatMessage getReportableMessage(Long memberId, Long messageId) {
        ChatMessage message = chatMessageRepository
                .findByIdForUpdate(messageId)
                .filter(found -> !found.isHidden())
                .orElseThrow(() -> new BusinessException(ErrorCode.CHAT_MESSAGE_NOT_FOUND_EXCEPTION));
        if (message.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.REPORT_NOT_ALLOWED_EXCEPTION);
        }
        return message;
    }

    // 신고가 쌓이거나 관리자가 처리할 때 쓴다. 가리면 보낸 회원에게 제재를 주고 다시 보이게 하면 취소한다. 이미 지운 메시지면 아무 일도 하지 않는다
    @Transactional
    public void changeHidden(Long messageId, boolean hidden) {
        chatMessageRepository
                .findByIdForUpdate(messageId)
                .filter(message -> message.isHidden() != hidden)
                .ifPresent(message -> {
                    message.changeHidden(hidden);
                    if (hidden) {
                        chatSanctionService.createSanction(
                                message.getMemberId(), ReportTargetType.CHAT_MESSAGE, messageId);
                    } else {
                        chatSanctionService.cancelSanction(ReportTargetType.CHAT_MESSAGE, messageId);
                    }
                    applicationEventPublisher.publishEvent(
                            new ChatMessageChangedEvent(chatMessageMapper.toResponse(message, null)));
                });
    }

    // 신고 때문에 보관 기간이 지나도 남아 있던 메시지를 관리자가 확인한 뒤 지운다 (POL-CHAT-15)
    @Transactional
    public void deleteIfExpired(Long messageId) {
        chatMessageRepository.deleteByIdAndCreatedBefore(
                messageId, LocalDateTime.now(KOREA_ZONE).minus(RETENTION));
    }

    private void validateSendRate(Long memberId) {
        LocalDateTime windowStart = LocalDateTime.now().minusSeconds(RATE_LIMIT_WINDOW_SECONDS);
        long sentCount = chatMessageRepository.countByMemberIdAndCreatedAtAfter(memberId, windowStart);
        if (sentCount >= MAX_MESSAGES_PER_WINDOW) {
            throw new BusinessException(ErrorCode.CHAT_MESSAGE_TOO_FREQUENT_EXCEPTION);
        }
    }
}
