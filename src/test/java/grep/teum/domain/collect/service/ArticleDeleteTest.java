package grep.teum.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import grep.teum.domain.collect.mapper.ArticleMapper;
import grep.teum.domain.collect.repository.ArticleRepository;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArticleDeleteTest {

    private final ArticleRepository articleRepository = mock(ArticleRepository.class);
    private final ArticleService articleService =
            new ArticleService(articleRepository, mock(ArticleMapper.class), mock(Validator.class));

    @Test
    void 빈_목록이면_저장소를_호출하지_않고_0을_돌려준다() {
        // given
        List<Long> articleIds = List.of();

        // when
        int deleted = articleService.deleteArticles(articleIds);

        // then
        assertThat(deleted).isZero();
        verifyNoInteractions(articleRepository);
    }
}
