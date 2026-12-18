package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.readme.domain.collect.mapper.ArticleMapper;
import com.readme.domain.collect.repository.ArticleRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import jakarta.validation.Validator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ArticleLatestSizeTest {

    private final ArticleRepository articleRepository = mock(ArticleRepository.class);
    private final ArticleMapper articleMapper = mock(ArticleMapper.class);
    private final ArticleService articleService =
            new ArticleService(articleRepository, articleMapper, mock(Validator.class));

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void size가_0_이하이면_조회하지_않고_입력값_예외를_던진다(int size) {
        // given
        Long sourceId = 1L;

        // when
        // then
        assertThatThrownBy(() -> articleService.findLatestArticles(sourceId, null, null, size))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION);
        verifyNoInteractions(articleRepository, articleMapper);
    }

    @ParameterizedTest
    @ValueSource(ints = {101, Integer.MAX_VALUE})
    void size가_100보다_크면_조회하지_않고_입력값_예외를_던진다(int size) {
        // given
        Long sourceId = 1L;

        // when
        // then
        assertThatThrownBy(() -> articleService.findLatestArticles(sourceId, null, null, size))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION);
        verifyNoInteractions(articleRepository, articleMapper);
    }
}
