package grep.teum.domain.game.forge.dto.response;

import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponType;
import java.util.List;

/**
 * 대장간 규칙 전체. 화면은 이름·확률·비용·보상을 하드코딩하지 않고 이 응답을 쓴다.
 *
 * <p>일반 무기를 종류마다 처음 +20으로 만들면
 * 계정 전투력이 powerBonusPerMastery(천분율, powerBonusTotal = 100%)만큼 오른다.
 *
 * <p>강화 확률은 천분율(chanceTotal = 100%), 무기를 만들 때 희귀도 확률은 만분율(forgeChanceTotal = 100%).
 */
public record ForgeCatalogResponse(
        List<Kind> kinds,
        List<RarityInfo> rarities,
        long forgeCost,
        long attendanceGold,
        long streakBonusGold,
        int streakBonusDays,
        int weaponLimit,
        int powerBonusTotal,
        int powerBonusPerMastery,
        int chanceTotal,
        int forgeChanceTotal,
        DuelRule duel) {

    // forms: 모습 5가지의 이름 [+1~5, +6~10, +11~15, +16~19, +20]. name은 대표 이름(+20 모습)
    public record Kind(
            WeaponKind code,
            WeaponType type,
            String typeLabel,
            Rarity rarity,
            String name,
            String description,
            List<String> forms) {}

    // forgeChance: 만들 때 나올 확률(만분율). awakenTo: +20을 각성하면 되는 희귀도(없으면 null), awakenLevel은 그때 시작 단계.
    // enhanceTable: +1→+2부터 +19→+20까지 한 단계씩
    public record RarityInfo(
            Rarity code,
            String label,
            int forgeChance,
            int basePower,
            Rarity awakenTo,
            int awakenLevel,
            List<Step> enhanceTable) {}

    public record Step(int level, long cost, int success, int keep, int down, int destroy, int jump) {}

    // luckPercent: 타격 한 번에 곱하는 운의 폭(±%). rewards: fromLevel 단계부터 받는 기본 보상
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
