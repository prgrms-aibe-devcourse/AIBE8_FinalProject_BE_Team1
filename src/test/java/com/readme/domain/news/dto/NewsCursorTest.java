package com.readme.domain.news.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class NewsCursorTest {

    @Test
    void 인코딩한_커서를_디코딩하면_마이크로초까지_같은_값이다() {
        NewsCursor cursor = new NewsCursor(1, LocalDateTime.of(2026, 12, 8, 9, 0, 0, 123_456_000), 101L);

        NewsCursor decoded = NewsCursor.decode(cursor.encode());

        assertThat(decoded).isEqualTo(cursor);
        assertThat(decoded.publishedAt().getNano()).isEqualTo(123_456_000);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void 커서가_없으면_첫_페이지_커서다(String value) {
        assertThat(NewsCursor.decode(value)).isEqualTo(NewsCursor.first());
    }

    @Test
    void Base64가_아니면_잘못된_커서_예외() {
        assertInvalid("@@not-base64@@");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "0|2026-12-08T09:00",
                "0|2026-12-08T09:00|101|9",
                "zero|2026-12-08T09:00|101",
                "0|2026-12-08T09:00|abc",
                "0|2026-12-08 09:00|101",
                "0|어제|101"
            })
    void 칸_수가_3이_아니거나_숫자나_시각이_아니면_잘못된_커서_예외(String raw) {
        assertInvalid(Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8)));
    }

    private void assertInvalid(String value) {
        assertThatThrownBy(() -> NewsCursor.decode(value))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NEWS_INVALID_CURSOR_EXCEPTION);
    }
}
