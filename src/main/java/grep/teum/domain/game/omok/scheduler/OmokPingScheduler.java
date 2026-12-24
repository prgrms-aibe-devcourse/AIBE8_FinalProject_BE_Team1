package grep.teum.domain.game.omok.scheduler;

import grep.teum.domain.game.omok.controller.OmokSocketSender;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 30초마다 모든 연결에 ping을 보낸다. 배포 서버 앞의 nginx는 60초 동안 오가는 것이 없으면(기본값) 연결을 끊는다.
 */
@Component
@RequiredArgsConstructor
public class OmokPingScheduler {

    private final OmokSocketSender omokSocketSender;

    @Scheduled(fixedRate = 30_000)
    public void ping() {
        omokSocketSender.pingAll();
    }
}
