package grep.teum.domain.game.omok.service;

import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.omok.repository.OmokMatchRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.Synchronized;
import org.springframework.stereotype.Service;

/**
 * 오목 대전 매칭. 대기 목록에 넣고, 2명이 모이면 판을 만든다. 먼저 기다린 사람이 흑이다.
 *
 * <p>"대국 중인지 보기 → 대기 중인지 보기 → 넣기 → 2명 꺼내기"를 한 번에 한 사람만 하도록 잠근다.
 * 잠그지 않으면 두 사람이 동시에 눌렀을 때 같은 대기자를 둘 다 꺼내 판이 2개 생긴다.
 */
@Service
@RequiredArgsConstructor
public class OmokMatchService {

    private final OmokGameRepository omokGameRepository;
    private final OmokMatchRepository omokMatchRepository;

    @Synchronized
    public Optional<OmokGame> match(Long memberId) {

        // 이미 대국 중인가?
        if (omokGameRepository.findGameIdByMemberId(memberId).isPresent()) {
            throw new BusinessException(ErrorCode.OMOK_ALREADY_PLAYING_EXCEPTION);
        }

        // 이미 대기 줄에 있는가?
        if (omokMatchRepository.isWaiting(memberId)) {
            throw new BusinessException(ErrorCode.OMOK_ALREADY_WAITING_EXCEPTION);
        }

        // 대기 줄에 넣기
        omokMatchRepository.addWaiting(memberId);

        // 대기 목록에 2명 이상이면 판 만들기
        if (omokMatchRepository.getWaitingSize() >= 2) {
            // 먼저 꺼낸 사람 흑
            Long blackMemberId = omokMatchRepository.getWaitingMember();
            Long whiteMemberId = omokMatchRepository.getWaitingMember();

            // 판 번호 생성해 새로운 판 만들기
            String gameId = UUID.randomUUID().toString().substring(0, 8);
            OmokGame game = new OmokGame(gameId, blackMemberId, whiteMemberId, Instant.now());

            // 판 저장
            omokGameRepository.save(game);

            // 두 회원 모두 판 번호 저장
            omokGameRepository.saveGameIdByMember(blackMemberId, gameId);
            omokGameRepository.saveGameIdByMember(whiteMemberId, gameId);

            return Optional.of(game);
        }

        // 2명 미만이면 기다리기
        return Optional.empty();
    }

    @Synchronized
    public void cancel(Long memberId) {
        omokMatchRepository.removeWaiting(memberId);
    }
}
