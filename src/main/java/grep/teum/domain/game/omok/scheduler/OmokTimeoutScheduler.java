package grep.teum.domain.game.omok.scheduler;

import grep.teum.domain.game.omok.controller.OmokBoardPublisher;
import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.service.OmokBattleService;
import java.io.IOException;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 1초마다 마감이 지난 대전 판을 찾아 차례를 넘기거나(한 수 마감) 끊긴 사람을 지게 하고(다시 접속할 시각), 두 사람에게 바뀐 판을 보낸다.
 *
 * <p>화면은 판에 담긴 마감 시각으로 스스로 세지만, 시간 초과 판정은 서버가 한다. 화면이 닫혀 있어도 판이 멈추지 않는다.
 */
@Component
@RequiredArgsConstructor
public class OmokTimeoutScheduler {

    private final OmokBattleService omokBattleService;
    private final OmokBoardPublisher omokBoardPublisher;

    @Scheduled(fixedRate = 1000)
    public void timeOutExpiredGames() {
        timeOutExpiredGames(Instant.now());
    }

    void timeOutExpiredGames(Instant now) {
        // 바뀐 판은 다음 확인 때 다시 나오지 않는다. 한 판을 못 보내거나 전적에 못 남겨도 나머지 판은 모두 처리하고, 실패는 그 뒤에 던진다
        IllegalStateException failure = null;
        for (OmokBoardResult result : omokBattleService.timeOutExpiredGames(now)) {
            try {
                omokBoardPublisher.publish(result);
            } catch (IOException | RuntimeException e) {
                if (failure == null) {
                    failure = new IllegalStateException("시간 초과로 바뀐 판을 보내거나 전적에 남기지 못했다");
                }
                failure.addSuppressed(e);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }
}
