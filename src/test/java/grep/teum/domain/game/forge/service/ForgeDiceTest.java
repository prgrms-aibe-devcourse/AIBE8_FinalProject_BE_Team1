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
        // 에픽 +10: 성공 297, 유지 525, 하락 120, 파괴 25, 도약 33
        assertThat(diceRolling(0).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.SUCCESS);
        assertThat(diceRolling(296).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.SUCCESS);
        assertThat(diceRolling(297).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.KEEP);
        assertThat(diceRolling(821).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.KEEP);
        assertThat(diceRolling(822).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.DOWN);
        assertThat(diceRolling(941).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.DOWN);
        assertThat(diceRolling(942).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.DESTROY);
        assertThat(diceRolling(966).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.DESTROY);
        assertThat(diceRolling(967).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.JUMP);
        assertThat(diceRolling(999).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.JUMP);
    }

    @Test
    void 하락과_파괴가_없는_단계에서는_유지_다음이_바로_도약이다() {
        // 에픽 +1: 성공 765, 유지 150, 도약 85
        assertThat(diceRolling(914).rollEnhance(Rarity.EPIC, 1)).isEqualTo(EnhanceResult.KEEP);
        assertThat(diceRolling(915).rollEnhance(Rarity.EPIC, 1)).isEqualTo(EnhanceResult.JUMP);
    }

    @Test
    void 플러스19에서는_도약이_없어_마지막_수도_파괴다() {
        assertThat(diceRolling(999).rollEnhance(Rarity.EPIC, 19)).isEqualTo(EnhanceResult.DESTROY);
    }

    @Test
    void 희귀도는_만분율_구간으로_뽑는다() {
        // 만분율: 일반 7890 · 희귀 1600 · 에픽 400 · 레전더리 90 · 특별 20
        assertThat(diceRolling(0).rollRarity()).isEqualTo(Rarity.COMMON);
        assertThat(diceRolling(7_889).rollRarity()).isEqualTo(Rarity.COMMON);
        assertThat(diceRolling(7_890).rollRarity()).isEqualTo(Rarity.RARE);
        assertThat(diceRolling(9_489).rollRarity()).isEqualTo(Rarity.RARE);
        assertThat(diceRolling(9_490).rollRarity()).isEqualTo(Rarity.EPIC);
        assertThat(diceRolling(9_889).rollRarity()).isEqualTo(Rarity.EPIC);
        assertThat(diceRolling(9_890).rollRarity()).isEqualTo(Rarity.LEGENDARY);
        assertThat(diceRolling(9_979).rollRarity()).isEqualTo(Rarity.LEGENDARY);
        assertThat(diceRolling(9_980).rollRarity()).isEqualTo(Rarity.SPECIAL);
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
