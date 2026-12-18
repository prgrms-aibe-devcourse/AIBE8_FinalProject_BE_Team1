package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.readme.domain.collect.mapper.ArticleMapper;
import com.readme.domain.collect.repository.ArticleRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import jakarta.validation.Validator;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ArticlePublishedBeforeDeleteInputTest {

    private final ArticleRepository articleRepository = mock(ArticleRepository.class);
    private final ArticleService articleService =
            new ArticleService(articleRepository, mock(ArticleMapper.class), mock(Validator.class));

    @Test
    void 출처_id가_null이면_지우지_않고_입력값_예외를_던진다() {
        // given
        LocalDateTime publishedBefore = LocalDateTime.of(2026, 12, 12, 10, 0);

        // when
        // then
        assertThatThrownBy(() -> articleService.deleteArticlesPublishedBefore(null, publishedBefore))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION);
        verifyNoInteractions(articleRepository);
    }

    @Test
    void 기준_시각이_null이면_지우지_않고_입력값_예외를_던진다() {
        // given
        Long sourceId = 1L;

        // when
        // then
        assertThatThrownBy(() -> articleService.deleteArticlesPublishedBefore(sourceId, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION);
        verifyNoInteractions(articleRepository);
    }
}
