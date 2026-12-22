package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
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
        // 에픽 +10: 성공 450, 유지 420, 하락 100, 파괴 30
        assertThat(diceRolling(0).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.SUCCESS);
        assertThat(diceRolling(449).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.SUCCESS);
        assertThat(diceRolling(450).rollEnhance(Rarity.EPIC, 10)).isEqualTo(EnhanceResult.KEEP);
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
    void 희귀도는_일반_85_희귀_14_에픽_1_구간이다() {
        assertThat(diceRolling(0).rollRarity()).isEqualTo(Rarity.COMMON);
        assertThat(diceRolling(84).rollRarity()).isEqualTo(Rarity.COMMON);
        assertThat(diceRolling(85).rollRarity()).isEqualTo(Rarity.RARE);
        assertThat(diceRolling(98).rollRarity()).isEqualTo(Rarity.RARE);
        assertThat(diceRolling(99).rollRarity()).isEqualTo(Rarity.EPIC);
    }

    @Test
    void 에픽이면_에픽_무기만_아니면_일반_무기만_나온다() {
        assertThat(diceRolling(0).rollKind(Rarity.EPIC).isEpic()).isTrue();
        assertThat(diceRolling(2).rollKind(Rarity.EPIC).isEpic()).isTrue();
        assertThat(diceRolling(14).rollKind(Rarity.COMMON).isEpic()).isFalse();
        assertThat(diceRolling(0).rollKind(Rarity.RARE)).isEqualTo(WeaponKind.WANDERER);
    }

    @Test
    void 결투_운은_095배에서_105배_사이다() {
        assertThat(diceRolling(0, 0).rollDuelLuck()).isCloseTo(0.95, within(1e-9));
        assertThat(diceRolling(0, 0.5).rollDuelLuck()).isCloseTo(1.0, within(1e-9));
        assertThat(diceRolling(0, Math.nextDown(1.0)).rollDuelLuck()).isCloseTo(1.05, within(1e-9));
    }
}
