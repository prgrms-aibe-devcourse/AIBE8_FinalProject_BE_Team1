package grep.teum.domain.news.listener;

import grep.teum.domain.keyword.dto.KeywordRegisteredEvent;
import grep.teum.domain.news.service.NewsArticleService;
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
public class NewsKeywordListener {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration TAG_PERIOD = Duration.ofDays(3);

    private final NewsArticleService newsArticleService;

    @EventListener
    public void handle(KeywordRegisteredEvent event) {
        LocalDateTime publishedFrom = LocalDateTime.now(SEOUL).minus(TAG_PERIOD);
        int tagged = newsArticleService.tagSavedArticles(event.keywordId(), publishedFrom);
        log.info("새 키워드 뉴스 태그 저장 keywordId={} 태그={}", event.keywordId(), tagged);
    }
}
