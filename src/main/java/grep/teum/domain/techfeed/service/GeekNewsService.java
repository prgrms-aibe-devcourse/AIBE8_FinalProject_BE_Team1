package grep.teum.domain.techfeed.service;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.collect.service.SourceService;
import grep.teum.domain.techfeed.dto.response.GeekNewsArticleResponse;
import grep.teum.domain.techfeed.enums.TechFeedSource;
import grep.teum.domain.techfeed.mapper.GeekNewsMapper;
import grep.teum.global.response.CursorResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GeekNewsService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration RETENTION = Duration.ofDays(7);
    private static final int PAGE_SIZE = 20;

    private final SourceService sourceService;
    private final ArticleService articleService;
    private final GeekNewsMapper geekNewsMapper;

    /**
     * 최근 7일 GeekNews 글을 최신순으로 20개씩 준다. 정리(하루 한 번) 전이라도 7일이 지난 글은 빼고 준다.
     * 출처가 꺼져 있어도 이미 모은 글은 보여 주려고 켜짐 여부를 따지지 않고 이름으로 찾는다. 출처가 없으면 빈 목록이다.
     */
    public CursorResponse<GeekNewsArticleResponse> getArticles(String cursor) {
        Optional<Long> sourceId = sourceService.findSourceIdByName(TechFeedSource.GEEKNEWS.getLabel());
        if (sourceId.isEmpty()) {
            return CursorResponse.empty();
        }
        LocalDateTime baseline = LocalDateTime.now(SEOUL).minus(RETENTION);
        CursorResponse<ArticleContent> page =
                articleService.findLatestArticles(sourceId.get(), baseline, cursor, PAGE_SIZE);
        return CursorResponse.of(
                page.items().stream().map(geekNewsMapper::toResponse).toList(), page.nextCursor(), page.hasNext());
    }
}
