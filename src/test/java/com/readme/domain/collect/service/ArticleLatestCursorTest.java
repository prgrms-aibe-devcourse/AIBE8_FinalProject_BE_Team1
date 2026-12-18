package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.readme.domain.collect.mapper.ArticleMapper;
import com.readme.domain.collect.repository.ArticleRepository;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ArticleLatestCursorTest {

    private final ArticleRepository articleRepository = mock(ArticleRepository.class);
    private final ArticleMapper articleMapper = mock(ArticleMapper.class);
    private final ArticleService articleService =
            new ArticleService(articleRepository, articleMapper, mock(Validator.class));

    @ParameterizedTest
    @MethodSource("invalidCursors")
    void 커서를_해석할_수_없으면_조회하지_않고_커서_예외를_던진다(String cursor) {
        // given
        Long sourceId = 1L;

        // when
        // then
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
}
