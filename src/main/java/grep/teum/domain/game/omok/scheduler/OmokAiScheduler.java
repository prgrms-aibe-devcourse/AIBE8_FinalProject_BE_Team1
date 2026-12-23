package grep.teum.domain.game.omok.scheduler;

import grep.teum.domain.game.omok.controller.OmokBoardPublisher;
import grep.teum.domain.game.omok.controller.OmokSocketSender;
import grep.teum.domain.game.omok.dto.OmokMatchResult;
import grep.teum.domain.game.omok.service.OmokBattleService;
import grep.teum.domain.game.omok.service.OmokMatchService;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 1초마다 오래 기다린 회원을 AI와 붙이고, AI 차례인 판에 AI의 수를 둔다.
 */
@Component
@RequiredArgsConstructor
public class OmokAiScheduler {

    private final OmokMatchService omokMatchService;
    private final OmokBattleService omokBattleService;
    private final OmokSocketSender omokSocketSender;
    private final OmokBoardPublisher omokBoardPublisher;

    @Scheduled(fixedRate = 1000)
    public void matchWithAi() throws IOException {
        matchWithAi(Instant.now());
    }

    void matchWithAi(Instant now) throws IOException {
        Optional<OmokMatchResult> match = omokMatchService.matchWithAi(now);
        if (match.isPresent()) {
            omokSocketSender.sendMatched(match.get());
        }
    }

    @Scheduled(fixedRate = 1000)
    public void moveAi() {
        moveAi(Instant.now());
    }

    void moveAi(Instant now) {
        omokBoardPublisher.publishAll(omokBattleService.moveAi(now));
    }
}
