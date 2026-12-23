package grep.teum.domain.game.forge.enums;

import grep.teum.domain.game.forge.service.ForgeRule;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 무기 희귀도.
 *
 * <ul>
 *   <li>basePower: +1 무기의 전투력. 한 단계 오를 때마다 5%씩 커진다 ({@link ForgeRule#power}).
 *   <li>forgeChance: 무기를 새로 만들 때 이 희귀도가 나올 확률 (만분율, 합 {@link ForgeRule#FORGE_CHANCE_TOTAL}).
 *   <li>awakenLevel: 이 희귀도의 +20 무기를 각성하면 다음 희귀도({@link #awakenRarity})의 몇 단계에서 다시 시작하는지.
 *       각성 전보다 전투력이 조금 높아지게 맞췄다 (일반 +20 253 → 에픽 +10 264, 희귀 +20 291 → 에픽 +13 305,
 *       에픽 +20 430 → 레전더리 +14 434). 각성하지 않는 희귀도는 0.
 *   <li>successPercent·riskPercent·costPercent: 강화 확률표의 성공, 하락·파괴, 비용에 곱하는 배수(%).
 *       흔한 무기일수록 +20까지 빨리 가고, 레전더리가 가장 어렵고 비싸다 ({@link ForgeRule#chancesAt}).
 *   <li>sellMultiplier: +9까지 팔 때 값에 곱하는 배수.
 *   <li>highLevelSellPercent: +10부터 팔 때 값에 곱하는 배수(%). 값이 커서 sellMultiplier보다 작게 둔다.
 * </ul>
 *
 * <p>특별은 재미용 무기(대파 검, 꽁꽁 언 고등어 등)라 에픽보다 약하고, 각성하지 않는다.
 */
@Getter
@RequiredArgsConstructor
public enum Rarity {
    COMMON("일반", 100, 7_890, 10, 110, 80, 80, 1.0, 100),
    RARE("희귀", 115, 1_600, 13, 104, 90, 100, 1.5, 130),
    EPIC("에픽", 170, 400, 14, 100, 100, 100, 3.0, 140),
    LEGENDARY("레전더리", 230, 90, 0, 95, 110, 120, 5.0, 180),
    SPECIAL("특별", 150, 20, 0, 100, 100, 100, 3.0, 140);

    private final String label;
    private final int basePower;
    private final int forgeChance;
    private final int awakenLevel;
    private final int successPercent;
    private final int riskPercent;
    private final int costPercent;
    private final double sellMultiplier;
    private final int highLevelSellPercent;

    // +20을 각성하면 되는 희귀도. 레전더리·특별은 각성하지 않아서 null
    public Rarity awakenRarity() {
        return switch (this) {
            case COMMON, RARE -> EPIC;
            case EPIC -> LEGENDARY;
            case LEGENDARY, SPECIAL -> null;
        };
    }
}
