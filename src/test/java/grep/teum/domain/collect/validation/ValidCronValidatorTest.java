package grep.teum.domain.collect.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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

    @ParameterizedTest
    @ValueSource(strings = {"0 * * * *", "0 60 * * * *", "@hourly", "@daily"})
    void 자리_수나_범위가_틀리거나_매크로인_cron이면_실패한다(String cron) {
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
}
