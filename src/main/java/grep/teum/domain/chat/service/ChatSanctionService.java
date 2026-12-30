package grep.teum.domain.chat.service;

import grep.teum.domain.chat.entity.ChatSanction;
import grep.teum.domain.chat.repository.ChatSanctionRepository;
import grep.teum.domain.report.dto.response.SanctionResponse;
import grep.teum.domain.report.enums.ReportTargetType;
import grep.teum.domain.report.enums.SanctionType;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatSanctionService {

    private static final int REPEAT_WINDOW_HOURS = 24;

    private final ChatSanctionRepository chatSanctionRepository;

    // 단계를 저장하지 않고 계산한다. 관리자가 기각해 한 줄을 지우면 그 뒤에 받은 단계도 함께 바뀐다
    public SanctionResponse getMySanction(Long memberId) {
        List<ChatSanction> sanctions = chatSanctionRepository.findAllByMemberIdOrderByCreatedAtAscIdAsc(memberId);
        SanctionType type = null;
        LocalDateTime hiddenAt = null;
        for (ChatSanction sanction : sanctions) {
            type = nextType(type, hiddenAt, sanction.getCreatedAt());
            hiddenAt = sanction.getCreatedAt();
        }
        if (type == null) return new SanctionResponse(0, null, null);

        LocalDateTime endsAt = hiddenAt.plusDays(type.getSuspensionDays());
        return new SanctionResponse(sanctions.size(), type, endsAt.isAfter(LocalDateTime.now()) ? endsAt : null);
    }

    // 경고를 받고 24시간 안에 또 가려지면 금지하고, 금지된 적이 있으면 계속 7일이다 (POL-CHAT-17)
    private SanctionType nextType(SanctionType previous, LocalDateTime previousHiddenAt, LocalDateTime hiddenAt) {
        if (previous == null) return SanctionType.WARNING;
        if (previous != SanctionType.WARNING) return SanctionType.SEVEN_DAYS;
        return hiddenAt.isAfter(previousHiddenAt.plusHours(REPEAT_WINDOW_HOURS))
                ? SanctionType.WARNING
                : SanctionType.THREE_DAYS;
    }

    public void validateNotSuspended(Long memberId) {
        LocalDateTime suspendedUntil = getMySanction(memberId).suspendedUntil();
        if (suspendedUntil != null) {
            throw new BusinessException(
                    ErrorCode.CHAT_SUSPENDED_EXCEPTION, Map.of("suspendedUntil", suspendedUntil.toString()));
        }
    }

    @Transactional
    public void createSanction(Long memberId, ReportTargetType targetType, Long targetId) {
        chatSanctionRepository.save(new ChatSanction(memberId, targetType, targetId));
    }

    @Transactional
    public void cancelSanction(ReportTargetType targetType, Long targetId) {
        chatSanctionRepository.deleteByTarget(targetType, targetId);
    }

    // 탈퇴한 지 2주가 지난 회원의 제재를 지울 때 쓴다
    @Transactional
    public void deleteSanctionsByMemberIds(Collection<Long> memberIds) {
        chatSanctionRepository.deleteAllByMemberIdIn(memberIds);
    }
}
