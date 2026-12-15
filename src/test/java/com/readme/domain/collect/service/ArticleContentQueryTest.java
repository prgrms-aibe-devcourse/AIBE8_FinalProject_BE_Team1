package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.readme.domain.collect.mapper.ArticleMapper;
import com.readme.domain.collect.repository.ArticleRepository;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

class ArticleContentQueryTest {

    private final ArticleRepository articleRepository = mock(ArticleRepository.class);
    private final ArticleMapper articleMapper = mock(ArticleMapper.class);
    private final ArticleService articleService =
            new ArticleService(articleRepository, articleMapper, mock(Validator.class));

    @Test
    void 빈_목록이면_저장소와_매퍼를_호출하지_않는다() {
        assertThat(articleService.findArticleContents(List.of())).isEmpty();

        verifyNoInteractions(articleRepository, articleMapper);
    }

    @Test
    void DB_조회_오류를_그대로_전달한다() {
        List<Long> ids = List.of(1L);
        var exception = new DataAccessResourceFailureException("조회 실패");
        when(articleRepository.findAllById(ids)).thenThrow(exception);

        assertThatThrownBy(() -> articleService.findArticleContents(ids)).isSameAs(exception);
        verifyNoInteractions(articleMapper);
    }
}
