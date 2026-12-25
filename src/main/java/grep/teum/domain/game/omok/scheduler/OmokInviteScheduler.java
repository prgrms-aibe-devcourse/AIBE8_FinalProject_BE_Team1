package grep.teum.domain.game.omok.scheduler;

import grep.teum.domain.game.omok.controller.OmokSocketSender;
import grep.teum.domain.game.omok.enums.OmokInviteCloseReason;
import grep.teum.domain.game.omok.service.OmokMatchService;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 1초마다 30초가 지난 친구 대국 초대를 지우고 두 사람에게 알린다.
 */
@Component
@RequiredArgsConstructor
public class OmokInviteScheduler {

    private final OmokMatchService omokMatchService;
    private final OmokSocketSender omokSocketSender;

    @Scheduled(fixedRate = 1000)
    public void expireInvites() {
        expireInvites(Instant.now());
    }

    void expireInvites(Instant now) {
        omokSocketSender.sendInvitesClosed(omokMatchService.expireInvites(now), OmokInviteCloseReason.EXPIRED);
    }
}
