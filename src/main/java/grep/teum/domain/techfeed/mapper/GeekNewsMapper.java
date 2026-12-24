package grep.teum.domain.techfeed.mapper;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.techfeed.dto.response.GeekNewsArticleResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedArticleResponse;
import grep.teum.domain.techfeed.enums.TechFeedSource;
import org.springframework.stereotype.Component;

@Component
public class GeekNewsMapper {

    // GeekNews는 요약이 있고 토론 링크가 없다
    public TechFeedArticleResponse toArticleResponse(ArticleContent content) {
        return new TechFeedArticleResponse(
                TechFeedSource.GEEKNEWS.getLabel(),
                content.id(),
                content.title(),
                content.summary(),
                content.link(),
                null,
                content.publishedAt());
    }

    public GeekNewsArticleResponse toResponse(ArticleContent content) {
        return new GeekNewsArticleResponse(
                content.id(),
                content.title(),
                content.summary(),
                content.link(),
                TechFeedSource.GEEKNEWS.getLabel(),
                content.publishedAt());
    }
}
