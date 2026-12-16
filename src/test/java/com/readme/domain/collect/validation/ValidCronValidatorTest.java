package com.readme.domain.collect.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ValidCronValidatorTest {

    private final ValidCronValidator validator = new ValidCronValidator();

    @Test
    void 올바른_cron이면_통과한다() {
        // given
        String cron = "0 0 * * * *";

        // when
        boolean valid = validator.isValid(cron, null);

        // then
        assertThat(valid).isTrue();
    }

    @Test
    void 자리_수가_틀리면_실패한다() {
        // given
        String cron = "0 * * * *";

        // when
        boolean valid = validator.isValid(cron, null);

        // then
        assertThat(valid).isFalse();
    }

    @Test
    void 범위를_넘으면_실패한다() {
        // given
        String cron = "0 60 * * * *";

        // when
        boolean valid = validator.isValid(cron, null);

        // then
        assertThat(valid).isFalse();
    }

    @Test
    void null이나_빈_값이면_통과한다() {
        // given
        String empty = "";

        // when
        boolean nullValid = validator.isValid(null, null);
        boolean emptyValid = validator.isValid(empty, null);

        // then
        assertThat(nullValid).isTrue();
        assertThat(emptyValid).isTrue();
    }

    @Test
    void 매크로_cron이면_실패한다() {
        // given
        String hourly = "@hourly";
        String daily = "@daily";

        // when
        boolean hourlyValid = validator.isValid(hourly, null);
        boolean dailyValid = validator.isValid(daily, null);

        // then
        assertThat(hourlyValid).isFalse();
        assertThat(dailyValid).isFalse();
    }
}
