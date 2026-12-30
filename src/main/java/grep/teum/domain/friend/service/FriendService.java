package grep.teum.domain.friend.service;

import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.domain.friend.dto.response.FriendProfileResponse;
import grep.teum.domain.friend.dto.response.FriendResponse;
import grep.teum.domain.friend.entity.Friend;
import grep.teum.domain.friend.repository.FriendRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FriendService {

    private final FriendRepository friendRepository;
    private final MemberService memberService;
    private final MemberBlockService memberBlockService;

    public FriendProfileResponse getFriendProfile(Long memberId, String friendCode) {
        return new FriendProfileResponse(getAddableMember(memberId, friendCode).getNickname());
    }

    @Transactional
    public void createFriend(Long memberId, String friendCode) {
        Long friendId = getAddableMember(memberId, friendCode).getId();
        // 위 검사 뒤에 상대가 차단하면 차단한 사이인데 친구로 남는다. 저장이 끝날 때까지 차단을 기다리게 하고 다시 본다
        if (memberBlockService.existsBlockBetweenForShare(memberId, friendId)) {
            throw new BusinessException(ErrorCode.FRIEND_CODE_NOT_FOUND_EXCEPTION);
        }
        if (friendRepository.createIfAbsent(memberId, friendId, LocalDateTime.now()) == 0) {
            throw new BusinessException(ErrorCode.ALREADY_FRIEND_EXCEPTION);
        }
    }

    // 차단 관계도 없는 코드로 답한다. 따로 알려 주면 차단당한 사실이 드러난다
    private Member getAddableMember(Long memberId, String friendCode) {
        Member member = memberService
                .findByFriendCode(friendCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.FRIEND_CODE_NOT_FOUND_EXCEPTION));
        if (member.getId().equals(memberId)) {
            throw new BusinessException(ErrorCode.OWN_FRIEND_CODE_EXCEPTION);
        }
        if (memberBlockService.existsBlockBetween(memberId, member.getId())) {
            throw new BusinessException(ErrorCode.FRIEND_CODE_NOT_FOUND_EXCEPTION);
        }
        if (friendRepository.existsBetween(memberId, member.getId())) {
            throw new BusinessException(ErrorCode.ALREADY_FRIEND_EXCEPTION);
        }
        return member;
    }

    // 탈퇴한 회원은 닉네임이 없어 빠진다. 줄은 남겨 두어서 2주 안에 복구하면 다시 보인다
    public List<FriendResponse> getFriends(Long memberId) {
        List<Long> friendIds = friendRepository.findAllByMemberId(memberId).stream()
                .map(friend -> friend.getFriendIdOf(memberId))
                .toList();
        Map<Long, String> nicknames = memberService.findNicknames(friendIds);
        return friendIds.stream()
                .filter(nicknames::containsKey)
                .map(friendId -> new FriendResponse(friendId, nicknames.get(friendId)))
                .toList();
    }

    // 친구끼리만 하는 기능(게임·채팅)이 쓴다. 탈퇴한 회원의 친구 줄도 남아 있으므로 상대가 탈퇴했는지는 따로 확인한다
    public boolean existsFriendBetween(Long memberId, Long otherMemberId) {
        return friendRepository.existsBetween(memberId, otherMemberId);
    }

    // 친구 줄의 번호. 친구를 끊었다가 다시 친구가 되면 새 번호가 된다
    public Optional<Long> findFriendshipId(Long memberId, Long otherMemberId) {
        return friendRepository.findIdBetween(memberId, otherMemberId);
    }

    public Set<Long> findFriendshipIds(Long memberId) {
        return friendRepository.findAllByMemberId(memberId).stream()
                .map(Friend::getId)
                .collect(Collectors.toSet());
    }

    // 두 친구가 동시에 같은 일을 하지 않게 한다. 먼저 잠근 쪽의 트랜잭션이 끝날 때까지 기다린다
    @Transactional
    public Long lockFriendBetween(Long memberId, Long otherMemberId) {
        return friendRepository
                .findBetweenForUpdate(memberId, otherMemberId)
                .map(Friend::getId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FRIEND_EXCEPTION));
    }

    // 한 쌍에 한 줄이라 한 명이 지우면 양쪽 목록에서 사라진다
    @Transactional
    public void deleteFriend(Long memberId, Long friendId) {
        friendRepository.deleteBetween(memberId, friendId);
    }
}
