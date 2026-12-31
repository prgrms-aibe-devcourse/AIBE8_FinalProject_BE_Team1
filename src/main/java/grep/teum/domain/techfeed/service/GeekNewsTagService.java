package grep.teum.domain.techfeed.service;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.dto.SourceInfo;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.collect.service.SourceService;
import grep.teum.domain.keyword.service.KeywordMatcher;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.techfeed.entity.GeekNewsTag;
import grep.teum.domain.techfeed.enums.TechFeedSource;
import grep.teum.domain.techfeed.repository.GeekNewsTagRepository;
import grep.teum.global.response.CursorResponse;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GeekNewsTagService {

    private static final int PAGE_SIZE = 100;

    private final GeekNewsTagRepository geekNewsTagRepository;
    private final KeywordService keywordService;
    private final SourceService sourceService;
    private final ArticleService articleService;

    /**
     * 새 GeekNews 글마다 제목·요약에 걸린 키워드를 태그로 저장하고, 저장한 태그 수를 돌려준다.
     */
    @Transactional
    public int createTags(List<ArticleContent> contents) {
        List<GeekNewsTag> tags = contents.stream()
                .flatMap(content -> keywordService.match(content.title(), content.summary()).keywordIds().stream()
                        .map(keywordId -> new GeekNewsTag(content.id(), keywordId, content.publishedAt())))
                .toList();
        return geekNewsTagRepository.saveAll(tags).size();
    }

    @Transactional
    public int tagSavedArticles(Long keywordId, LocalDateTime publishedFrom) {
        Optional<Long> sourceId = sourceService.findSourceIdByName(TechFeedSource.GEEKNEWS.getLabel());
        if (sourceId.isEmpty()) {
            return 0;
        }

        KeywordMatcher matcher = keywordService.getMatcherOf(keywordId);
        int tagged = 0;
        String cursor = null;
        CursorResponse<ArticleContent> page;

        do {
            page = articleService.findLatestArticles(sourceId.get(), publishedFrom, cursor, PAGE_SIZE);
            List<GeekNewsTag> tags = page.items().stream()
                    .filter(content -> matcher.matches(content.title(), content.summary()))
                    .map(content -> new GeekNewsTag(content.id(), keywordId, content.publishedAt()))
                    .toList();
            tagged += geekNewsTagRepository.saveAll(tags).size();
            cursor = page.nextCursor();
        } while (page.hasNext());
        return tagged;
    }

    /**
     * cutoff보다 먼저 발행된 GeekNews 태그와 글을 지우고, 지운 글 수를 돌려준다.
     * 태그와 글이 따로 남지 않게 한 트랜잭션에서 지운다.
     */
    @Transactional
    public int deletePublishedBefore(LocalDateTime cutoff) {
        geekNewsTagRepository.deleteAllPublishedBefore(cutoff);

        int deleted = 0;

        // 테크 피드 출처 중 article에 글을 저장하는 것은 GeekNews뿐이다. HN은 hn_item에 저장한다
        for (SourceInfo source : sourceService.findEnabledSources(SourceDomain.TECH_FEED)) {
            deleted += articleService.deleteArticlesPublishedBefore(source.id(), cutoff);
        }
        return deleted;
    }
}
