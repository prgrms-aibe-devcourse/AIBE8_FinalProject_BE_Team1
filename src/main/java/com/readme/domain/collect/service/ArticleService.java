package com.readme.domain.collect.service;

import com.readme.domain.collect.dto.ArticleContent;
import com.readme.domain.collect.dto.ArticleSaveRequest;
import com.readme.domain.collect.mapper.ArticleMapper;
import com.readme.domain.collect.repository.ArticleRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArticleService {

    private static final String GUID_UNIQUE_KEY = "uk_article_source_guid";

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

    public List<ArticleContent> findArticleContents(List<Long> articleIds) {
        if (articleIds.isEmpty()) return List.of();
        return articleMapper.toContentList(articleRepository.findAllById(articleIds));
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
}
