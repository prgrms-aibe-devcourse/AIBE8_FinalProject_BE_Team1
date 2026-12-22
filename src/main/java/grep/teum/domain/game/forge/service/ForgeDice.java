package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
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
        if (roll < success) {
            return EnhanceResult.SUCCESS;
        }
        if (roll < keep) {
            return EnhanceResult.KEEP;
        }
        if (roll < down) {
            return EnhanceResult.DOWN;
        }
        return EnhanceResult.DESTROY;
    }

    // 0~99 중 하나를 뽑아 희귀도별 확률(%) 구간에 맞춘다
    public Rarity rollRarity() {
        int roll = random.nextInt(100);
        int sum = 0;
        for (Rarity rarity : Rarity.values()) {
            sum += rarity.getForgeChance();
            if (roll < sum) {
                return rarity;
            }
        }
        throw new IllegalStateException("희귀도 확률의 합이 100이 아니다");
    }

    // 에픽이 나오면 세 종류 에픽 중 하나, 아니면 일반 무기 15종 중 하나
    public WeaponKind rollKind(Rarity rarity) {
        List<WeaponKind> pool = Arrays.stream(WeaponKind.values())
                .filter(kind -> kind.isEpic() == (rarity == Rarity.EPIC))
                .toList();
        return pool.get(random.nextInt(pool.size()));
    }

    // 결투 점수에 곱하는 운: 0.95 ~ 1.05배
    public double rollDuelLuck() {
        return 1 - ForgeRule.DUEL_LUCK + random.nextDouble() * ForgeRule.DUEL_LUCK * 2;
    }
}
