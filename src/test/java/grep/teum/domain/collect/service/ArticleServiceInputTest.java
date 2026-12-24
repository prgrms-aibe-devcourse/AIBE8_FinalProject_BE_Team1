package grep.teum.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import grep.teum.domain.collect.mapper.ArticleMapper;
import grep.teum.domain.collect.repository.ArticleRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class ArticleServiceInputTest {

    private final ArticleRepository articleRepository = mock(ArticleRepository.class);
    private final ArticleMapper articleMapper = mock(ArticleMapper.class);
    private final ArticleService articleService =
            new ArticleService(articleRepository, articleMapper, mock(Validator.class));

    @Test
    void 빈_목록으로_글_내용을_조회하면_저장소와_매퍼를_호출하지_않는다() {
        assertThat(articleService.findArticleContents(List.of())).isEmpty();
        verifyNoInteractions(articleRepository, articleMapper);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 101, Integer.MAX_VALUE})
    void size가_1부터_100_사이가_아니면_조회하지_않고_입력값_예외를_던진다(int size) {
        // given
        Long sourceId = 1L;

        // when & then
        assertThatThrownBy(() -> articleService.findLatestArticles(sourceId, null, null, size))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION);
        verifyNoInteractions(articleRepository, articleMapper);
    }

    @ParameterizedTest
    @MethodSource("invalidCursors")
    void 커서를_해석할_수_없으면_조회하지_않고_커서_예외를_던진다(String cursor) {
        // given
        Long sourceId = 1L;

        // when & then
        assertThatThrownBy(() -> articleService.findLatestArticles(sourceId, null, cursor, 20))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ARTICLE_INVALID_CURSOR_EXCEPTION);
        verifyNoInteractions(articleRepository, articleMapper);
    }

    static Stream<String> invalidCursors() {
        return Stream.of(
                "!!!not-base64", encode("2026-12-18T10:00"), encode("not-a-date|1"), encode("2026-12-18T10:00|abc"));
    }

    private static String encode(String raw) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void 빈_목록으로_글을_지우면_저장소를_호출하지_않고_0을_돌려준다() {
        // given
        List<Long> articleIds = List.of();

        // when
        int deleted = articleService.deleteArticles(articleIds);

        // then
        assertThat(deleted).isZero();
        verifyNoInteractions(articleRepository);
    }

    @Test
    void 출처_id가_null이면_지우지_않고_입력값_예외를_던진다() {
        // given
        LocalDateTime publishedBefore = LocalDateTime.of(2026, 12, 12, 10, 0);

        // when & then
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

        // when & then
        assertThatThrownBy(() -> articleService.deleteArticlesPublishedBefore(sourceId, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION);
        verifyNoInteractions(articleRepository);
    }
}
