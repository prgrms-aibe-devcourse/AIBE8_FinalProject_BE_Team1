package grep.teum.domain.game.record.enums;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OmokTierTest {

    @ParameterizedTest
    @CsvSource({
        "0, INTERN",
        "999, INTERN",
        "1000, JUNIOR",
        "1199, JUNIOR",
        "1200, MID",
        "1400, SENIOR",
        "1600, STAFF",
        "1799, STAFF",
        "1800, PRINCIPAL",
        "5000, PRINCIPAL"
    })
    void 점수가_넘은_가장_높은_티어다(int score, OmokTier tier) {
        assertThat(OmokTier.of(score)).isEqualTo(tier);
    }
}
