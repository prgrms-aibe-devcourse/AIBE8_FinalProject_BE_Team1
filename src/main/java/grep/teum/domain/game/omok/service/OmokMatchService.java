package grep.teum.domain.game.omok.service;

import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.game.omok.dto.OmokInvite;
import grep.teum.domain.game.omok.dto.OmokInviteResult;
import grep.teum.domain.game.omok.dto.OmokMatchResult;
import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.omok.repository.OmokInviteRepository;
import grep.teum.domain.game.omok.repository.OmokMatchRepository;
import grep.teum.domain.game.omok.repository.OmokSessionRepository;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import lombok.Synchronized;
import org.springframework.stereotype.Service;

/**
 * 오목 대전 매칭. 기다리는 사람이 없으면 줄에 세우고, 있으면 그 사람과 판을 만든다. 먼저 기다린 사람이 흑이다.
 * AI 대전(연습)은 줄에 서지 않고 바로 판을 만든다.
 * 친구 대국은 초대를 보내고 친구가 수락하면 판을 만든다. 흑과 백은 랜덤이다.
 *
 * <p>"대국 중인지 보기 → 대기 중인지 보기 → 기다리는 사람과 판 만들기(없으면 줄에 서기)"를 한 번에 한 사람만 하도록 잠근다.
 * 잠그지 않으면 두 사람이 동시에 눌렀을 때 같은 대기자를 둘 다 꺼내 판이 2개 생긴다. 그래서 줄에는 많아야 한 명이 선다.
 *
 * <p>초대도 같은 잠금을 쓴다. 대기 중이거나 대국 중인 사람은 초대를 보낼 수 없고, 대국을 시작하면 그 사람의 초대가 모두 사라진다.
 * 그래서 남아 있는 초대의 두 사람은 언제나 대국 중이 아니다.
 */
@Service
@RequiredArgsConstructor
public class OmokMatchService {

    // 초대에 답할 수 있는 시간
    public static final Duration INVITE_TIME = Duration.ofSeconds(30);

    private final OmokGameRepository omokGameRepository;
    private final OmokMatchRepository omokMatchRepository;
    private final OmokInviteRepository omokInviteRepository;
    private final OmokSessionRepository omokSessionRepository;
    private final GameRecordService gameRecordService;
    private final FriendService friendService;
    private final MemberService memberService;

    @Synchronized
    public Optional<OmokMatchResult> match(Long memberId) {
        validateCanStart(memberId);

        // 기다리는 사람이 없으면 줄에 서서 기다리기
        if (omokMatchRepository.getWaitingSize() == 0) {
            omokMatchRepository.addWaiting(memberId);
            return Optional.empty();
        }

        // 먼저 기다린 사람이 흑
        return Optional.of(startGame(omokMatchRepository.peekWaitingMember(), memberId, false));
    }

    /**
     * AI 대전(연습). 기다리지 않고 바로 판을 만든다. 회원이 흑이다.
     */
    @Synchronized
    public OmokMatchResult matchWithAi(Long memberId) {
        validateCanStart(memberId);
        return startGame(memberId, OmokGame.AI_MEMBER_ID, false);
    }

    /**
     * 친구를 초대한다. 그 친구도 나를 초대해 둔 상태면 바로 판을 만든다.
     */
    @Synchronized
    public OmokInviteResult invite(Long memberId, Long friendId) {
        validateCanStart(memberId);
        validateFriend(memberId, friendId);
        if (findInvite(friendId, memberId).isPresent()) {
            return new OmokInviteResult(null, startFriendGame(friendId, memberId));
        }
        if (omokGameRepository.findGameIdByMemberId(friendId).isPresent()) {
            throw new BusinessException(ErrorCode.OMOK_FRIEND_PLAYING_EXCEPTION);
        }
        if (omokSessionRepository.findByMemberId(friendId).isEmpty()) {
            throw new BusinessException(ErrorCode.OMOK_FRIEND_OFFLINE_EXCEPTION);
        }
        OmokInvite invite = new OmokInvite(
                memberId,
                memberService.getMember(memberId).getNickname(),
                friendId,
                memberService.getMember(friendId).getNickname(),
                Instant.now().plus(INVITE_TIME));
        omokInviteRepository.save(invite);
        return new OmokInviteResult(invite, null);
    }

    // 초대를 받은 뒤 친구를 끊거나 차단했을 수 있어서 친구인지 다시 본다. 대전 찾기 중이었으면 줄에서 빠진다
    @Synchronized
    public OmokMatchResult acceptInvite(Long memberId, Long inviterId) {
        if (findInvite(inviterId, memberId).isEmpty()) {
            throw new BusinessException(ErrorCode.OMOK_INVITE_NOT_FOUND_EXCEPTION);
        }
        validateFriend(memberId, inviterId);
        return startFriendGame(inviterId, memberId);
    }

    // 거절·취소는 이미 사라진 초대면 아무 일도 하지 않는다. 지운 초대를 돌려준다
    @Synchronized
    public List<OmokInvite> rejectInvite(Long memberId, Long inviterId) {
        return omokInviteRepository.deleteAll(
                invite -> invite.isSentBy(inviterId) && invite.inviteeId().equals(memberId));
    }

    @Synchronized
    public List<OmokInvite> cancelInvite(Long memberId) {
        return omokInviteRepository.deleteAll(invite -> invite.isSentBy(memberId));
    }

    @Synchronized
    public List<OmokInvite> expireInvites(Instant now) {
        return omokInviteRepository.deleteAll(invite -> invite.isExpired(now));
    }

    // 회원이 보냈거나 받은 초대. 새로고침한 화면에 다시 보여 준다
    @Synchronized
    public List<OmokInvite> findInvites(Long memberId) {
        return omokInviteRepository.findAllByMemberId(memberId);
    }

    @Synchronized
    public void cancel(Long memberId) {
        omokMatchRepository.removeWaiting(memberId);
    }

    // 연결이 모두 끊긴 회원을 대기 줄에서 빼고 초대도 지운다. 지운 초대를 돌려준다
    @Synchronized
    public List<OmokInvite> leave(Long memberId) {
        omokMatchRepository.removeWaiting(memberId);
        return omokInviteRepository.deleteAll(invite -> invite.has(memberId));
    }

    private void validateCanStart(Long memberId) {
        if (omokGameRepository.findGameIdByMemberId(memberId).isPresent()) {
            throw new BusinessException(ErrorCode.OMOK_ALREADY_PLAYING_EXCEPTION);
        }
        if (omokMatchRepository.isWaiting(memberId)) {
            throw new BusinessException(ErrorCode.OMOK_ALREADY_WAITING_EXCEPTION);
        }
        if (omokInviteRepository.findByInviterId(memberId).isPresent()) {
            throw new BusinessException(ErrorCode.OMOK_ALREADY_INVITED_EXCEPTION);
        }
    }

    private void validateFriend(Long memberId, Long friendId) {
        if (friendId == null || !friendService.existsFriendBetween(memberId, friendId)) {
            throw new BusinessException(ErrorCode.NOT_FRIEND_EXCEPTION);
        }
    }

    // 아직 답할 수 있는 초대. 시간이 지났으면 스케줄러가 지우기 전이라도 없는 것으로 본다
    private Optional<OmokInvite> findInvite(Long inviterId, Long inviteeId) {
        return omokInviteRepository
                .findByInviterId(inviterId)
                .filter(invite -> invite.inviteeId().equals(inviteeId) && !invite.isExpired(Instant.now()));
    }

    private OmokMatchResult startFriendGame(Long memberId, Long friendId) {
        return ThreadLocalRandom.current().nextBoolean()
                ? startGame(memberId, friendId, true)
                : startGame(friendId, memberId, true);
    }

    // 두 사람의 닉네임·전적을 판을 만들기 전에 찾는다. 찾지 못하면 판도 만들지 않고 줄과 초대도 그대로다.
    // 판을 만든 뒤 찾다 실패하면 아무도 모르는 판이 시간 초과로 끝나 전적에 남는다
    private OmokMatchResult startGame(Long blackMemberId, Long whiteMemberId, boolean friendGame) {
        GamePlayerResponse black = gameRecordService.getPlayer(blackMemberId);
        GamePlayerResponse white = whiteMemberId.equals(OmokGame.AI_MEMBER_ID)
                ? OmokAi.PLAYER
                : gameRecordService.getPlayer(whiteMemberId);

        // 끝난 판의 번호는 전적에 영구히 남으므로(unique) 잘라 쓰지 않는다
        String gameId = UUID.randomUUID().toString();
        OmokGame game = new OmokGame(gameId, blackMemberId, whiteMemberId, friendGame, Instant.now());
        omokGameRepository.save(game);
        omokGameRepository.saveGameIdByMember(blackMemberId, gameId);
        // AI는 여러 판을 동시에 두므로 대국 중 기록을 남기지 않는다
        if (!game.isAgainstAi()) {
            omokGameRepository.saveGameIdByMember(whiteMemberId, gameId);
        }

        omokMatchRepository.removeWaiting(blackMemberId);
        omokMatchRepository.removeWaiting(whiteMemberId);
        // 두 사람 사이의 초대는 이 판이 된 것이라 사라졌다고 알리지 않는다
        List<OmokInvite> closedInvites =
                omokInviteRepository
                        .deleteAll(invite -> invite.has(blackMemberId) || invite.has(whiteMemberId))
                        .stream()
                        .filter(invite -> !(invite.has(blackMemberId) && invite.has(whiteMemberId)))
                        .toList();
        return new OmokMatchResult(game, black, white, closedInvites);
    }
}
