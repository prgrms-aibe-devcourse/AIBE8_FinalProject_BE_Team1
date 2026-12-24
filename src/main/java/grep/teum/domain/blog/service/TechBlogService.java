package grep.teum.domain.blog.service;

import grep.teum.domain.blog.dto.response.TechBlogArticleResponse;
import grep.teum.domain.blog.dto.response.TechBlogCompanyResponse;
import grep.teum.domain.blog.mapper.TechBlogMapper;
import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.dto.SourceInfo;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.collect.service.SourceService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TechBlogService {

    private static final int PAGE_SIZE = 20;

    private final SourceService sourceService;
    private final ArticleService articleService;
    private final TechBlogMapper techBlogMapper;

    public List<TechBlogCompanyResponse> getCompanies() {
        List<SourceInfo> sources = sourceService.findEnabledSources(SourceDomain.TECH_BLOG);
        return techBlogMapper.toCompanyResponseList(sources);
    }

    public CursorResponse<TechBlogArticleResponse> getArticles(Long sourceId, String cursor) {
        SourceInfo source = sourceService
                .findEnabledSource(sourceId, SourceDomain.TECH_BLOG)
                .orElseThrow(() -> new BusinessException(ErrorCode.TECH_BLOG_NOT_FOUND_EXCEPTION));

        CursorResponse<ArticleContent> page = articleService.findLatestArticles(sourceId, null, cursor, PAGE_SIZE);
        List<TechBlogArticleResponse> items = page.items().stream()
                .map(article -> techBlogMapper.toArticleResponse(article, source.name()))
                .toList();
        return CursorResponse.of(items, page.nextCursor(), page.hasNext());
    }
}
