package com.readme.domain.blog.service;

import com.readme.domain.blog.dto.response.TechBlogArticleResponse;
import com.readme.domain.blog.dto.response.TechBlogCompanyResponse;
import com.readme.domain.blog.mapper.TechBlogMapper;
import com.readme.domain.collect.dto.ArticleContent;
import com.readme.domain.collect.dto.SourceInfo;
import com.readme.domain.collect.enums.SourceDomain;
import com.readme.domain.collect.service.ArticleService;
import com.readme.domain.collect.service.SourceService;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import com.readme.global.response.CursorResponse;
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
        return techBlogMapper.toCompanyResponses(sources);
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
