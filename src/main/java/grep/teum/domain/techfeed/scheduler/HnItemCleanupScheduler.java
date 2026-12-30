package grep.teum.domain.techfeed.scheduler;

import grep.teum.domain.techfeed.service.HnItemService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 화면에서 빠진 Hacker News 글을 매일 지운다. (테크 피드 정책 POL-FEED-16)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HnItemCleanupScheduler {

    private final HnItemService hnItemService;

    // 회원 정리와 같은 오전 10시 (서버 시간)
    @Scheduled(cron = "0 0 10 * * *")
    public void deleteHiddenItems() {
        int count = hnItemService.deleteHiddenItems();
        log.info("화면에서 빠진 Hacker News 글 {}개를 지웠다", count);
    }
}
