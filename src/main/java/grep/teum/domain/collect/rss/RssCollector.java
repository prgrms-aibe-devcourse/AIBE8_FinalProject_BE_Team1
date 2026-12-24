package grep.teum.domain.collect.rss;

import grep.teum.domain.collect.dto.ArticleSaveRequest;
import grep.teum.domain.collect.dto.CollectResult;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RssCollector {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final RssReader rssReader;
    private final ArticleService articleService;

    public CollectResult collect(Source source, List<Long> newArticleIds) {
        List<FeedItem> items = rssReader.read(source.getUrl());
        Set<String> savedGuids = findSavedGuids(source.getId(), items);
        int saved = 0;
        int duplicate = 0;
        int skipped = 0;
        for (FeedItem item : items) {
            if (savedGuids.contains(item.guid())) {
                duplicate++;
                continue;
            }
            String summary = SummaryCleaner.clean(item.summary(), item.content(), source.getSummaryMaxLength());
            ArticleSaveRequest request = toRequest(source.getId(), item, summary);
            try {
                Long articleId = articleService.saveWithoutDuplicateCheck(request);
                newArticleIds.add(articleId);
                saved++;
            } catch (BusinessException e) {
                if (e.getErrorCode() != ErrorCode.INVALID_INPUT_EXCEPTION) throw e;
                skipped++;
            } catch (DataIntegrityViolationException e) {
                // 중복 검사 뒤 다른 수집이 같은 글을 먼저 저장한 경우
                if (!articleService.isGuidDuplicate(e)) throw e;
                duplicate++;
            }
        }
        return new CollectResult(saved, duplicate, skipped);
    }

    private Set<String> findSavedGuids(Long sourceId, List<FeedItem> items) {
        List<String> guids =
                items.stream().map(FeedItem::guid).filter(Objects::nonNull).toList();
        return articleService.findSavedGuids(sourceId, guids);
    }

    private ArticleSaveRequest toRequest(Long sourceId, FeedItem item, String summary) {
        LocalDateTime publishedAt = item.publishedAt() != null ? item.publishedAt() : LocalDateTime.now(SEOUL);
        return new ArticleSaveRequest(sourceId, item.guid(), item.title(), summary, item.link(), publishedAt);
    }
}
