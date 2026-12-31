package grep.teum.domain.techfeed.listener;

import grep.teum.domain.keyword.dto.KeywordRegisteredEvent;
import grep.teum.domain.techfeed.service.GeekNewsTagService;
import grep.teum.domain.techfeed.service.HnItemService;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TechFeedKeywordListener {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration GEEKNEWS_TAG_PERIOD = Duration.ofDays(7);

    private final HnItemService hnItemService;
    private final GeekNewsTagService geekNewsTagService;

    @EventListener
    public void handle(KeywordRegisteredEvent event) {
        LocalDateTime publishedFrom = LocalDateTime.now(SEOUL).minus(GEEKNEWS_TAG_PERIOD);
        int hnTagged = hnItemService.tagSavedItems(event.keywordId());
        int geekNewsTagged = geekNewsTagService.tagSavedArticles(event.keywordId(), publishedFrom);
        log.info("새 키워드 테크 피드 태그 저장 keywordId={} HN={} GeekNews={}", event.keywordId(), hnTagged, geekNewsTagged);
    }
}
