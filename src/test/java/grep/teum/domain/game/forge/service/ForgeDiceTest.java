package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponType;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class ForgeDiceTest {

    // nextInt는 roll을, nextDouble은 fraction을 그대로 내는 난수
    private static ForgeDice diceRolling(int roll, double fraction) {
        return new ForgeDice(new RandomGenerator() {
            @Override
            public long nextLong() {
                throw new UnsupportedOperationException();
            }

            @Override
            public int nextInt(int bound) {
                return roll;
            }

            @Override
            public double nextDouble() {
                return fraction;
            }
        });
    }

    private static ForgeDice diceRolling(int roll) {
        return diceRolling(roll, 0);
    }

    @Test
    void 강화는_뽑은_수가_확률표의_어느_구간에_드는지로_정한다() {
        // 에픽 +10: 성공 405, 유지 465, 하락 100, 파괴 30
        assertThat(diceRolling(0).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.SUCCESS);
        assertThat(diceRolling(404).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.SUCCESS);
        assertThat(diceRolling(405).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.KEEP);
        assertThat(diceRolling(869).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.KEEP);
        assertThat(diceRolling(870).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.DOWN);
        assertThat(diceRolling(969).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.DOWN);
        assertThat(diceRolling(970).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.DESTROY);
        assertThat(diceRolling(999).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.DESTROY);
    }

    @Test
    void 하락과_파괴가_없는_단계는_마지막_수도_유지다() {
        assertThat(diceRolling(999).rollEnhance(Rarity.EPIC, 1)).isEqualTo(EnhanceResult.KEEP);
    }

    @Test
    void 희귀도는_만분율_구간으로_뽑는다() {
        // 만분율: 일반 8500 · 희귀 1300 · 에픽 170 · 레전더리 25 · 특별 5
        assertThat(diceRolling(0).rollRarity()).isEqualTo(Rarity.COMMON);
        assertThat(diceRolling(8_499).rollRarity()).isEqualTo(Rarity.COMMON);
        assertThat(diceRolling(8_500).rollRarity()).isEqualTo(Rarity.RARE);
        assertThat(diceRolling(9_799).rollRarity()).isEqualTo(Rarity.RARE);
        assertThat(diceRolling(9_800).rollRarity()).isEqualTo(Rarity.EPIC);
        assertThat(diceRolling(9_969).rollRarity()).isEqualTo(Rarity.EPIC);
        assertThat(diceRolling(9_970).rollRarity()).isEqualTo(Rarity.LEGENDARY);
        assertThat(diceRolling(9_994).rollRarity()).isEqualTo(Rarity.LEGENDARY);
        assertThat(diceRolling(9_995).rollRarity()).isEqualTo(Rarity.SPECIAL);
        assertThat(diceRolling(9_999).rollRarity()).isEqualTo(Rarity.SPECIAL);
    }

    @Test
    void 뽑은_희귀도의_무기만_나온다() {
        for (Rarity rarity : Rarity.values()) {
            assertThat(diceRolling(0).rollKind(rarity).getRarity()).isEqualTo(rarity);
        }
        assertThat(diceRolling(24).rollKind(Rarity.COMMON).getRarity()).isEqualTo(Rarity.COMMON);
        assertThat(diceRolling(0).rollKind(Rarity.RARE)).isEqualTo(WeaponKind.AZURE);
    }

    @Test
    void 결투_운은_095배에서_105배_사이다() {
        assertThat(diceRolling(0, 0).rollDuelLuck()).isCloseTo(0.95, within(1e-9));
        assertThat(diceRolling(0, 0.5).rollDuelLuck()).isCloseTo(1.0, within(1e-9));
        assertThat(diceRolling(0, Math.nextDown(1.0)).rollDuelLuck()).isCloseTo(1.05, within(1e-9));
    }

    @Test
    void 각성할_무기는_같은_종류_그_희귀도의_무기_중에서_뽑는다() {
        assertThat(diceRolling(0).rollKind(WeaponType.STAFF, Rarity.LEGENDARY)).isEqualTo(WeaponKind.MILLENNIUM);
        assertThat(diceRolling(1).rollKind(WeaponType.STAFF, Rarity.LEGENDARY)).isEqualTo(WeaponKind.VIOLET);
        assertThat(diceRolling(0).rollKind(WeaponType.AXE, Rarity.EPIC).getType())
                .isEqualTo(WeaponType.AXE);
    }
}
