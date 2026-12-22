package grep.teum.domain.game.forge.dto.response;

import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponType;
import java.util.List;

/**
 * 대장간 규칙 전체. 화면은 이름·확률·비용·보상을 하드코딩하지 않고 이 응답을 쓴다. 확률은 천분율(chanceTotal = 100%).
 */
public record ForgeCatalogResponse(
        List<Kind> kinds,
        List<RarityInfo> rarities,
        long forgeCost,
        long attendanceGold,
        long streakBonusGold,
        int streakBonusDays,
        int weaponLimit,
        int chanceTotal,
        DuelRule duel) {

    // tierNames: 5단계마다 바뀌는 이름 [+1~5, +6~10, +11~15, +16~20]
    public record Kind(
            WeaponKind code,
            WeaponType type,
            String typeLabel,
            boolean epic,
            String description,
            List<String> tierNames) {}

    // enhanceTable: +1→+2부터 +19→+20까지 한 단계씩
    public record RarityInfo(
            Rarity code, String label, int forgeChance, int basePower, int awakenLevel, List<Step> enhanceTable) {}

    public record Step(int level, long cost, int success, int keep, int down, int destroy) {}

    // luckPercent: 점수에 곱하는 운의 폭(±%). rewards: fromLevel 단계부터 받는 기본 보상
    public record DuelRule(
            int limitPerDay,
            int defenseRewardLimitPerDay,
            int luckPercent,
            List<DuelReward> rewards,
            List<WinRewardPercent> winRewardPercents) {}

    public record DuelReward(int fromLevel, long win, long draw, long lose) {}

    // 이겼을 때 상대가 나보다 levelGap 단계 높으면 기본 보상의 percent%. 첫 값은 그 이하, 마지막 값은 그 이상에도 쓴다
    public record WinRewardPercent(int levelGap, int percent) {}
}
