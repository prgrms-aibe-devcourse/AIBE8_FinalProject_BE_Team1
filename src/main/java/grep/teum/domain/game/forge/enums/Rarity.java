package grep.teum.domain.game.forge.enums;

import grep.teum.domain.game.forge.service.ForgeRule;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 무기 희귀도.
 *
 * <ul>
 *   <li>basePower: +1 무기의 전투력. 한 단계 오를 때마다 5%씩 커진다 ({@link ForgeRule#power}).
 *   <li>forgeChance: 무기를 새로 만들 때 이 희귀도가 나올 확률(%).
 *   <li>awakenLevel: +20을 찍고 에픽으로 각성하면 몇 단계에서 다시 시작하는지. 각성 전보다 전투력이 조금 높아지게 맞췄다.
 *   <li>sellMultiplier: 팔 때 값에 곱하는 배수.
 *   <li>successPercent·riskPercent·costPercent: 강화 확률표의 성공, 하락·파괴, 비용에 곱하는 배수(%).
 *       흔한 무기일수록 +20까지 빨리 가게 했다 ({@link ForgeRule#chancesAt}).
 * </ul>
 */
@Getter
@RequiredArgsConstructor
public enum Rarity {
    COMMON("일반", 100, 85, 10, 1.0, 110, 80, 80),
    RARE("희귀", 115, 14, 13, 1.5, 104, 90, 100),
    EPIC("에픽", 170, 1, 0, 3.0, 100, 100, 100);

    private final String label;
    private final int basePower;
    private final int forgeChance;
    private final int awakenLevel;
    private final double sellMultiplier;
    private final int successPercent;
    private final int riskPercent;
    private final int costPercent;
}
