package com.readme.domain.collect.service;

import com.readme.domain.collect.dto.ArticleSaveRequest;
import com.readme.domain.collect.mapper.ArticleMapper;
import com.readme.domain.collect.repository.ArticleRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import jakarta.validation.Validator;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArticleService {

    private final ArticleRepository articleRepository;
    private final ArticleMapper articleMapper;
    private final Validator validator;

    @Transactional
    public Optional<Long> save(ArticleSaveRequest request) {
        if (articleRepository.existsBySourceIdAndGuid(request.sourceId(), request.guid())) {
            return Optional.empty();
        }
        return Optional.of(saveNew(request));
    }

    @Transactional
    public Long saveNew(ArticleSaveRequest request) {
        if (!validator.validate(request).isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION);
        }
        return articleRepository.save(articleMapper.toEntity(request)).getId();
    }
}
