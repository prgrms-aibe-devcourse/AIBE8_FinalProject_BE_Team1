package com.readme.domain.news.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class NewsDataArticleTest {

    @Test
    void UTC_00시는_한국_시간_09시로_바뀐다() {
        assertThat(articleOf("2026-12-09T00:00:00Z").toSeoulPublishedAt())
                .isEqualTo(LocalDateTime.of(2026, 12, 9, 9, 0));
    }

    @Test
    void UTC_15시는_다음날_00시로_바뀐다() {
        assertThat(articleOf("2026-12-09T15:00:00Z").toSeoulPublishedAt())
                .isEqualTo(LocalDateTime.of(2026, 12, 10, 0, 0));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"2026-12-09T09:00:00+09:00", "2026-12-09 00:00:00", "2026-12-09T00:00:00"})
    void UTC_오프셋이_아니거나_형식이_다르면_예외(String publishedAt) {
        assertThatThrownBy(articleOf(publishedAt)::toSeoulPublishedAt)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION);
    }

    private NewsDataArticle articleOf(String publishedAt) {
        return new NewsDataArticle("id", "제목", null, null, publishedAt, null, null, false, null);
    }
}
