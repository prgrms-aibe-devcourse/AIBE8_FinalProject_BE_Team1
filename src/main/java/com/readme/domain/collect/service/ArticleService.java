package com.readme.domain.collect.service;

import com.readme.domain.collect.dto.ArticleContent;
import com.readme.domain.collect.dto.ArticleCursor;
import com.readme.domain.collect.dto.ArticleSaveRequest;
import com.readme.domain.collect.entity.Article;
import com.readme.domain.collect.mapper.ArticleMapper;
import com.readme.domain.collect.repository.ArticleRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import com.readme.global.response.CursorResponse;
import jakarta.validation.Validator;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArticleService {

    private static final String GUID_UNIQUE_KEY = "uk_article_source_guid";
    private static final int MAX_PAGE_SIZE = 100;

    private final ArticleRepository articleRepository;
    private final ArticleMapper articleMapper;
    private final Validator validator;

    @Transactional
    public Optional<Long> saveIfAbsent(ArticleSaveRequest request) {
        if (articleRepository.existsBySourceIdAndGuid(request.sourceId(), request.guid())) {
            return Optional.empty();
        }
        return Optional.of(saveWithoutDuplicateCheck(request));
    }

    @Transactional
    public Long saveWithoutDuplicateCheck(ArticleSaveRequest request) {
        if (!validator.validate(request).isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION);
        }
        return articleRepository.save(articleMapper.toEntity(request)).getId();
    }

    @Transactional
    public int deleteArticles(List<Long> articleIds) {
        if (articleIds.isEmpty()) return 0;
        return articleRepository.deleteAllByIds(articleIds);
    }

    @Transactional
    public int deleteArticlesPublishedBefore(Long sourceId, LocalDateTime publishedBefore) {
        if (sourceId == null || publishedBefore == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION);
        }
        return articleRepository.deleteAllBySourceIdPublishedBefore(sourceId, publishedBefore);
    }

    public List<ArticleContent> findArticleContents(List<Long> articleIds) {
        if (articleIds.isEmpty()) return List.of();
        return articleMapper.toContentList(articleRepository.findAllById(articleIds));
    }

    public CursorResponse<ArticleContent> findLatestArticles(
            Long sourceId, LocalDateTime baseline, String cursorValue, int size) {
        if (size <= 0 || size > MAX_PAGE_SIZE) throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION);

        ArticleCursor cursor = ArticleCursor.decode(cursorValue);
        List<Article> articles =
                articleRepository.findLatest(sourceId, baseline, cursor.publishedAt(), cursor.id(), Limit.of(size + 1));
        List<ArticleContent> rows = articleMapper.toContentList(articles);

        boolean hasNext = rows.size() > size;
        List<ArticleContent> items = hasNext ? rows.subList(0, size) : rows;
        String nextCursor = hasNext ? nextCursor(items.getLast()) : null;
        return CursorResponse.of(items, nextCursor, hasNext);
    }

    public boolean existsByLink(String link) {
        return articleRepository.existsByLink(link);
    }

    public Set<String> findSavedGuids(Long sourceId, List<String> guids) {
        if (guids.isEmpty()) return Set.of();
        return articleRepository.findSavedGuids(sourceId, guids);
    }

    public boolean isGuidDuplicate(DataIntegrityViolationException e) {
        return e.getCause() instanceof ConstraintViolationException cause
                && cause.getConstraintName() != null
                && cause.getConstraintName().endsWith(GUID_UNIQUE_KEY);
    }

    private String nextCursor(ArticleContent last) {
        return new ArticleCursor(last.publishedAt(), last.id()).encode();
    }
}
