package grep.teum.domain.game.omok.scheduler;

import grep.teum.domain.game.omok.controller.OmokBoardPublisher;
import grep.teum.domain.game.omok.service.OmokBattleService;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 1초마다 AI 차례인 판에 AI의 수를 두고, 바뀐 판을 보낸다.
 */
@Component
@RequiredArgsConstructor
public class OmokAiScheduler {

    private final OmokBattleService omokBattleService;
    private final OmokBoardPublisher omokBoardPublisher;

    @Scheduled(fixedRate = 1000)
    public void moveAi() {
        moveAi(Instant.now());
    }

    void moveAi(Instant now) {
        omokBoardPublisher.publishAll(omokBattleService.moveAi(now));
    }
}
