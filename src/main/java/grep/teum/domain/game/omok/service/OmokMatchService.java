package grep.teum.domain.game.omok.service;

import grep.teum.domain.game.omok.dto.OmokMatchResult;
import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.omok.repository.OmokMatchRepository;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.Synchronized;
import org.springframework.stereotype.Service;

/**
 * 오목 대전 매칭. 기다리는 사람이 없으면 줄에 세우고, 있으면 그 사람과 판을 만든다. 먼저 기다린 사람이 흑이다.
 * 상대가 오래 나타나지 않으면 AI와 판을 만든다.
 *
 * <p>"대국 중인지 보기 → 대기 중인지 보기 → 기다리는 사람과 판 만들기(없으면 줄에 서기)"를 한 번에 한 사람만 하도록 잠근다.
 * 잠그지 않으면 두 사람이 동시에 눌렀을 때 같은 대기자를 둘 다 꺼내 판이 2개 생긴다. 그래서 줄에는 많아야 한 명이 선다.
 */
@Service
@RequiredArgsConstructor
public class OmokMatchService {

    // 이만큼 기다려도 상대가 없으면 AI와 둔다
    public static final Duration AI_MATCH_WAIT = Duration.ofSeconds(10);

    private final OmokGameRepository omokGameRepository;
    private final OmokMatchRepository omokMatchRepository;
    private final GameRecordService gameRecordService;

    @Synchronized
    public Optional<OmokMatchResult> match(Long memberId) {

        // 이미 대국 중인가?
        if (omokGameRepository.findGameIdByMemberId(memberId).isPresent()) {
            throw new BusinessException(ErrorCode.OMOK_ALREADY_PLAYING_EXCEPTION);
        }

        // 이미 대기 줄에 있는가?
        if (omokMatchRepository.isWaiting(memberId)) {
            throw new BusinessException(ErrorCode.OMOK_ALREADY_WAITING_EXCEPTION);
        }

        // 기다리는 사람이 없으면 줄에 서서 기다리기
        if (omokMatchRepository.getWaitingSize() == 0) {
            omokMatchRepository.addWaiting(memberId, Instant.now());
            return Optional.empty();
        }

        // 먼저 기다린 사람이 흑. 두 사람의 닉네임·전적을 판을 만들기 전에 찾는다.
        // 찾지 못하면 판도 만들지 않고 줄도 그대로다. 판을 만든 뒤 찾다 실패하면 아무도 모르는 판이 시간 초과로 끝나 전적에 남는다
        Long blackMemberId = omokMatchRepository.peekWaitingMember();
        GamePlayerResponse black = gameRecordService.getPlayer(blackMemberId);
        GamePlayerResponse white = gameRecordService.getPlayer(memberId);
        omokMatchRepository.getWaitingMember();

        OmokGame game = createGame(blackMemberId, memberId);
        omokGameRepository.saveGameIdByMember(memberId, game.getId());
        return Optional.of(new OmokMatchResult(game, black, white));
    }

    /**
     * 오래 기다린 회원이 있으면 줄에서 빼고 AI와 두는 판을 만든다. 회원이 흑이다.
     *
     * @return 만든 판. 오래 기다린 회원이 없으면 빈 값
     */
    @Synchronized
    public Optional<OmokMatchResult> matchWithAi(Instant now) {
        Optional<Long> waitingMemberId = omokMatchRepository.findWaitingSince(now.minus(AI_MATCH_WAIT));
        if (waitingMemberId.isEmpty()) {
            return Optional.empty();
        }
        Long memberId = waitingMemberId.get();
        GamePlayerResponse player = gameRecordService.getPlayer(memberId);
        omokMatchRepository.removeWaiting(memberId);
        // AI는 여러 판을 동시에 두므로 대국 중 기록을 남기지 않는다
        OmokGame game = createGame(memberId, OmokGame.AI_MEMBER_ID);
        return Optional.of(new OmokMatchResult(game, player, OmokAi.PLAYER));
    }

    // 판을 만들어 저장하고 흑의 대국 중 기록을 남긴다. 끝난 판의 번호는 전적에 영구히 남으므로(unique) 잘라 쓰지 않는다
    private OmokGame createGame(Long blackMemberId, Long whiteMemberId) {
        String gameId = UUID.randomUUID().toString();
        OmokGame game = new OmokGame(gameId, blackMemberId, whiteMemberId, Instant.now());
        omokGameRepository.save(game);
        omokGameRepository.saveGameIdByMember(blackMemberId, gameId);
        return game;
    }

    @Synchronized
    public void cancel(Long memberId) {
        omokMatchRepository.removeWaiting(memberId);
    }
}
