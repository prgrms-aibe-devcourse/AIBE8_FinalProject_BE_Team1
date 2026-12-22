package grep.teum.domain.techfeed.listener;

import grep.teum.domain.collect.dto.CollectCompletedEvent;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.collect.service.SourceService;
import grep.teum.domain.techfeed.service.GeekNewsTagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * GeekNews 수집이 끝나면 새 글에 키워드 태그를 붙인다.
 * 테크 피드 출처 중 이 이벤트를 내는 것은 RSS·Atom 출처인 GeekNews뿐이다. HN은 API 수집이라 이벤트가 없다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GeekNewsTagListener {

    private final SourceService sourceService;
    private final ArticleService articleService;
    private final GeekNewsTagService geekNewsTagService;

    @EventListener
    public void handle(CollectCompletedEvent event) {
        try {
            tag(event);
        } catch (RuntimeException e) {
            log.error("GeekNews 태그 저장 중단 sourceId={}", event.sourceId(), e);
        }
    }

    private void tag(CollectCompletedEvent event) {
        if (event.newArticleIds().isEmpty()) {
            return;
        }

        if (sourceService.findSource(event.sourceId()).domain() != SourceDomain.TECH_FEED) {
            return;
        }

        int saved = geekNewsTagService.createTags(articleService.findArticleContents(event.newArticleIds()));
        log.info(
                "GeekNews 태그 저장 sourceId={} 글={} 태그={}",
                event.sourceId(),
                event.newArticleIds().size(),
                saved);
    }
}
