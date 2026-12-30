package grep.teum.domain.chat.scheduler;

import grep.teum.domain.chat.service.ChatMessageService;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatMessageCleanupScheduler {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration RETENTION = Duration.ofDays(7);

    private final ChatMessageService chatMessageService;

    @Scheduled(cron = "0 0 10 * * *")
    public void deleteOldMessages() {
        LocalDateTime cutoff = LocalDateTime.now(SEOUL).minus(RETENTION);
        int deleted = chatMessageService.deleteMessagesCreatedBefore(cutoff);
        log.info("보낸 지 7일 지난 익명 전체 채팅 메시지 {}개를 지웠다 cutoff={}", deleted, cutoff);
    }
}
