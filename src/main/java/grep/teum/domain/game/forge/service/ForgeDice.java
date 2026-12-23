package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponType;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * 대장간의 모든 확률 계산. 서버에서만 굴리고, 브라우저는 결과만 받는다.
 *
 * <p>여러 요청이 같은 객체를 함께 쓰므로 스레드에 안전한 SecureRandom을 쓴다. 테스트는 정해진 값을 내는 난수를 넣는다.
 */
@Component
public class ForgeDice {

    private final RandomGenerator random;

    public ForgeDice() {
        this(new SecureRandom());
    }

    ForgeDice(RandomGenerator random) {
        this.random = random;
    }

    // 0~999 중 하나를 뽑아 확률표(천분율)의 구간에 맞춰 결과를 정한다
    public EnhanceResult rollEnhance(Rarity rarity, int level) {
        int[] chances = ForgeRule.chancesAt(rarity, level);
        int roll = random.nextInt(ForgeRule.CHANCE_TOTAL);

        int success = chances[0];
        int keep = success + chances[1];
        int down = keep + chances[2];
        int destroy = down + chances[3];
        if (roll < success) {
            return EnhanceResult.SUCCESS;
        }
        if (roll < keep) {
            return EnhanceResult.KEEP;
        }
        if (roll < down) {
            return EnhanceResult.DOWN;
        }
        if (roll < destroy) {
            return EnhanceResult.DESTROY;
        }
        return EnhanceResult.JUMP;
    }

    // 0~9999 중 하나를 뽑아 희귀도별 확률(만분율) 구간에 맞춘다
    public Rarity rollRarity() {
        int roll = random.nextInt(ForgeRule.FORGE_CHANCE_TOTAL);
        int sum = 0;
        for (Rarity rarity : Rarity.values()) {
            sum += rarity.getForgeChance();
            if (roll < sum) {
                return rarity;
            }
        }
        throw new IllegalStateException("희귀도 확률의 합이 " + ForgeRule.FORGE_CHANCE_TOTAL + "이 아니다");
    }

    // 그 희귀도의 무기 중 하나 (예: 희귀면 희귀 무기 15종 중 하나)
    public WeaponKind rollKind(Rarity rarity) {
        return pickOne(Arrays.stream(WeaponKind.values())
                .filter(kind -> kind.getRarity() == rarity)
                .toList());
    }

    // 각성해서 받을 무기: 같은 종류·그 희귀도의 무기 중 하나 (지팡이 레전더리처럼 둘 이상이면 무작위)
    public WeaponKind rollKind(WeaponType type, Rarity rarity) {
        return pickOne(Arrays.stream(WeaponKind.values())
                .filter(kind -> kind.getType() == type && kind.getRarity() == rarity)
                .toList());
    }

    private WeaponKind pickOne(List<WeaponKind> pool) {
        return pool.get(random.nextInt(pool.size()));
    }

    // 결투 점수에 곱하는 운: 0.95 ~ 1.05배
    public double rollDuelLuck() {
        return 1 - ForgeRule.DUEL_LUCK + random.nextDouble() * ForgeRule.DUEL_LUCK * 2;
    }
}
