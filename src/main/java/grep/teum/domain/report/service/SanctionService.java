package grep.teum.domain.report.service;

import grep.teum.domain.report.dto.CountPerMember;
import grep.teum.domain.report.dto.response.SanctionResponse;
import grep.teum.domain.report.entity.Sanction;
import grep.teum.domain.report.enums.SanctionType;
import grep.teum.domain.report.repository.SanctionRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SanctionService {

    private final SanctionRepository sanctionRepository;

    public SanctionResponse getMySanction(Long memberId) {
        return sanctionRepository
                .findFirstByMemberIdOrderByIdDesc(memberId)
                .map(this::toResponse)
                .orElseGet(() -> new SanctionResponse(0, null, null));
    }

    private SanctionResponse toResponse(Sanction latest) {
        return new SanctionResponse(
                sanctionRepository.countByMemberId(latest.getMemberId()),
                latest.getType(),
                latest.isSuspendedAt(LocalDateTime.now()) ? latest.getEndsAt() : null);
    }

    // 회원마다 다음에 받을 제재
    public Map<Long, SanctionType> getNextTypes(Collection<Long> memberIds) {
        Map<Long, Long> counts = sanctionRepository.countByMemberIds(memberIds).stream()
                .collect(Collectors.toMap(CountPerMember::memberId, CountPerMember::count));
        return memberIds.stream()
                .distinct()
                .collect(Collectors.toMap(
                        Function.identity(), memberId -> SanctionType.next(counts.getOrDefault(memberId, 0L))));
    }

    // shortcut: 같은 회원의 신고 두 건을 관리자 둘이 같은 순간에 승인하면 같은 단계가 두 번 기록된다. 관리자가 늘면 회원을 잠근다
    @Transactional
    public void createSanction(Long memberId, Long reportId) {
        SanctionType type = SanctionType.next(sanctionRepository.countByMemberId(memberId));
        sanctionRepository.save(new Sanction(memberId, reportId, type, LocalDateTime.now()));
    }

    // 뒤 단계일수록 길어서 마지막 제재가 가장 늦게 끝난다. 그래서 마지막 것만 본다
    public void validateNotSuspended(Long memberId) {
        sanctionRepository
                .findFirstByMemberIdOrderByIdDesc(memberId)
                .filter(sanction -> sanction.isSuspendedAt(LocalDateTime.now()))
                .ifPresent(sanction -> {
                    throw new BusinessException(
                            ErrorCode.WRITING_SUSPENDED_EXCEPTION,
                            Map.of("suspendedUntil", sanction.getEndsAt().toString()));
                });
    }

    // 탈퇴한 지 2주가 지난 회원의 제재를 지울 때 쓴다. 정지는 길어야 7일이라 이미 끝났다
    @Transactional
    public void deleteSanctionsByMemberIds(Collection<Long> memberIds) {
        sanctionRepository.deleteAllByMemberIdIn(memberIds);
    }
}
