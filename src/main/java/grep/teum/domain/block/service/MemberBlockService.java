package grep.teum.domain.block.service;

import grep.teum.domain.block.dto.MemberBlockedEvent;
import grep.teum.domain.block.dto.response.BlockedMemberResponse;
import grep.teum.domain.block.entity.MemberBlock;
import grep.teum.domain.block.repository.MemberBlockRepository;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberBlockService {

    private final MemberBlockRepository memberBlockRepository;
    private final MemberService memberService;
    private final ApplicationEventPublisher eventPublisher;

    // 새로 차단했으면 true, 이미 차단한 회원이면 그대로 두고 false
    @Transactional
    public boolean createBlock(Long memberId, Long targetMemberId) {
        if (memberId.equals(targetMemberId)) {
            throw new BusinessException(ErrorCode.SELF_BLOCK_EXCEPTION);
        }
        Long blockedId = memberService.getMember(targetMemberId).getId();
        boolean created = memberBlockRepository.createIfAbsent(memberId, blockedId, LocalDateTime.now()) == 1;
        eventPublisher.publishEvent(new MemberBlockedEvent(memberId, blockedId));
        return created;
    }

    // 내가 막은 줄만 지운다. 상대도 나를 막았다면 여전히 서로 안 보인다
    @Transactional
    public void deleteBlock(Long memberId, Long targetMemberId) {
        memberBlockRepository.deleteByBlockerIdAndBlockedId(memberId, targetMemberId);
    }

    // 탈퇴한 회원은 닉네임이 없어 빠진다. 줄은 남겨 두어서 2주 안에 복구하면 다시 보인다
    public List<BlockedMemberResponse> getBlockedMembers(Long memberId) {
        List<Long> blockedIds = memberBlockRepository.findAllByBlockerIdOrderByIdDesc(memberId).stream()
                .map(MemberBlock::getBlockedId)
                .toList();
        Map<Long, String> nicknames = memberService.findNicknames(blockedIds);
        return blockedIds.stream()
                .filter(nicknames::containsKey)
                .map(blockedId -> new BlockedMemberResponse(blockedId, nicknames.get(blockedId)))
                .toList();
    }

    // 다른 도메인이 두 회원을 서로 안 보이게 할지 정할 때 쓴다. 누가 막았는지는 가리지 않는다
    public boolean existsBlockBetween(Long memberId, Long otherMemberId) {
        return memberBlockRepository.existsByBlockerIdAndBlockedId(memberId, otherMemberId)
                || memberBlockRepository.existsByBlockerIdAndBlockedId(otherMemberId, memberId);
    }

    // 다른 도메인이 글 목록처럼 여러 회원을 한 번에 거를 때 쓴다. 내가 막은 회원과 나를 막은 회원이 모두 들어간다
    public List<Long> getBlockRelatedMemberIds(Long memberId) {
        return memberBlockRepository.findAllRelatedMemberIds(memberId);
    }

    // 차단이 없어야만 저장하는 도메인이 쓴다. 부른 쪽 트랜잭션이 끝날 때까지 두 회원 사이의 새 차단을 기다리게 한다
    @Transactional
    public boolean existsBlockBetweenForShare(Long memberId, Long otherMemberId) {
        return memberBlockRepository.findForShare(memberId, otherMemberId).isPresent()
                || memberBlockRepository.findForShare(otherMemberId, memberId).isPresent();
    }
}
