package com.readme.domain.news.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class NewsDataArticleTest {

    @Test
    void UTC_00시는_한국_시간_09시로_바뀐다() {
        NewsDataArticle article = articleOf("2026-12-09 00:00:00", "UTC");

        assertThat(article.toSeoulPublishedAt()).isEqualTo(LocalDateTime.of(2026, 12, 9, 9, 0));
    }

    @Test
    void UTC_15시는_다음날_00시로_바뀐다() {
        NewsDataArticle article = articleOf("2026-12-09 15:00:00", "UTC");

        assertThat(article.toSeoulPublishedAt()).isEqualTo(LocalDateTime.of(2026, 12, 10, 0, 0));
    }

    @Test
    void 시간대가_UTC가_아니면_예외() {
        NewsDataArticle article = articleOf("2026-12-09 09:00:00", "Asia/Seoul");

        assertThatThrownBy(article::toSeoulPublishedAt)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION);
    }

    @Test
    void 발행_시각_형식이_다르면_예외() {
        NewsDataArticle article = articleOf("2026-12-09T00:00:00Z", "UTC");

        assertThatThrownBy(article::toSeoulPublishedAt)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION);
    }

    private NewsDataArticle articleOf(String pubDate, String pubDateTZ) {
        return new NewsDataArticle("id", "제목", null, null, pubDate, pubDateTZ, null, null, null, null, false);
    }
}
