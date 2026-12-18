package com.readme.domain.news.listener;

import static com.readme.domain.news.dto.NewsArticleCreateResult.Status;
import static com.readme.domain.news.dto.NewsArticleCreateResult.Status.*;

import com.readme.domain.collect.dto.ArticleContent;
import com.readme.domain.collect.dto.CollectCompletedEvent;
import com.readme.domain.collect.enums.SourceDomain;
import com.readme.domain.collect.service.ArticleService;
import com.readme.domain.collect.service.SourceService;
import com.readme.domain.news.dto.NewsArticleCreateResult;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.NewsFeed;
import com.readme.domain.news.mapper.NewsMapper;
import com.readme.domain.news.service.NewsArticleService;
import com.readme.domain.news.service.NewsListCache;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RssNewsListener {

    private final SourceService sourceService;
    private final ArticleService articleService;
    private final NewsArticleService newsArticleService;
    private final NewsMapper newsMapper;
    private final NewsListCache newsListCache;

    @EventListener
    public void handle(CollectCompletedEvent event) {
        try {
            register(event);
        } catch (RuntimeException e) {
            log.error("RSS 뉴스 등록 중단 sourceId={}", event.sourceId(), e);
        }
    }

    private void register(CollectCompletedEvent event) {
        if (event.newArticleIds().isEmpty()) {
            return;
        }

        if (sourceService.findSource(event.sourceId()).domain() != SourceDomain.NEWS) {
            return;
        }

        Map<Status, Integer> counts = new EnumMap<>(Status.class);
        int unknownPublisher = 0;
        int failed = 0;

        for (ArticleContent content : articleService.findArticleContents(event.newArticleIds())) {
            Optional<NewsFeed> feed = NewsFeed.fromLink(content.link());

            if (feed.isEmpty()) {
                log.warn("언론사를 찾지 못해 건너뜀 articleId={} link={}", content.id(), content.link());
                unknownPublisher++;
                continue;
            }

            try {
                NewsArticleCreateResult result =
                        newsArticleService.createNewsArticle(feed.get(), newsMapper.toRssNewsItem(content));
                counts.merge(result.status(), 1, Integer::sum);
            } catch (RuntimeException e) {
                log.warn("뉴스 기사 등록 실패 articleId={}", content.id(), e);
                failed++;
            }
        }

        if (counts.getOrDefault(SAVED, 0) > 0) {
            newsListCache.evict(Block.REALTIME);
        }

        log.info(
                "RSS 뉴스 등록 sourceId={} 저장={} 건너뜀={} 제외={} 언론사없음={} 실패={}",
                event.sourceId(),
                counts.getOrDefault(SAVED, 0),
                counts.getOrDefault(SKIPPED, 0),
                counts.getOrDefault(EXCLUDED, 0),
                unknownPublisher,
                failed);
    }
}
