package grep.teum.domain.game.forge.mapper;

import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse;
import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse.DuelReward;
import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse.DuelRule;
import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse.Kind;
import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse.RarityInfo;
import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse.Step;
import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse.WinRewardPercent;
import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.service.ForgeRule;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

@Component
public class ForgeCatalogMapper {

    public ForgeCatalogResponse toResponse() {
        return new ForgeCatalogResponse(
                Arrays.stream(WeaponKind.values()).map(this::toKind).toList(),
                Arrays.stream(Rarity.values()).map(this::toRarityInfo).toList(),
                ForgeRule.FORGE_COST,
                ForgeRule.ATTENDANCE_GOLD,
                ForgeRule.STREAK_BONUS_GOLD,
                ForgeRule.STREAK_BONUS_DAYS,
                ForgeRule.WEAPON_LIMIT,
                ForgeRule.POWER_BONUS_TOTAL,
                ForgeRule.POWER_BONUS_PER_MASTERY,
                ForgeRule.CHANCE_TOTAL,
                ForgeRule.FORGE_CHANCE_TOTAL,
                toDuelRule());
    }

    private Kind toKind(WeaponKind kind) {
        return new Kind(
                kind,
                kind.getType(),
                kind.getType().getLabel(),
                kind.getRarity(),
                kind.getName(),
                kind.getDescription(),
                kind.getForms());
    }

    private RarityInfo toRarityInfo(Rarity rarity) {
        List<Step> enhanceTable = IntStream.range(ForgeRule.MIN_LEVEL, ForgeRule.MAX_LEVEL)
                .mapToObj(level -> toStep(rarity, level))
                .toList();
        return new RarityInfo(
                rarity,
                rarity.getLabel(),
                rarity.getForgeChance(),
                rarity.getBasePower(),
                rarity.awakenRarity(),
                rarity.getAwakenLevel(),
                enhanceTable);
    }

    private Step toStep(Rarity rarity, int level) {
        int[] chances = ForgeRule.chancesAt(rarity, level);
        return new Step(
                level,
                ForgeRule.enhanceCost(rarity, level),
                chances[0],
                chances[1],
                chances[2],
                chances[3],
                chances[4]);
    }

    private DuelRule toDuelRule() {
        List<DuelReward> rewards = IntStream.rangeClosed(ForgeRule.MIN_LEVEL, ForgeRule.MAX_LEVEL)
                .filter(this::startsNewDuelReward)
                .mapToObj(level -> new DuelReward(
                        level,
                        ForgeRule.duelReward(level, DuelResult.WIN),
                        ForgeRule.duelReward(level, DuelResult.DRAW),
                        ForgeRule.duelReward(level, DuelResult.LOSE)))
                .toList();
        List<WinRewardPercent> winRewardPercents = Stream.iterate(
                        ForgeRule.MIN_GAP, gap -> gap <= ForgeRule.MAX_GAP, gap -> gap + 1)
                .map(gap -> new WinRewardPercent(gap, ForgeRule.winRewardPercentAtGap(gap)))
                .toList();
        return new DuelRule(
                ForgeRule.DUEL_LIMIT_PER_DAY,
                ForgeRule.DEFENSE_REWARD_LIMIT_PER_DAY,
                (int) Math.round(ForgeRule.DUEL_LUCK * 100),
                rewards,
                winRewardPercents);
    }

    // 결투 기본 보상이 바로 앞 단계와 달라지는 단계인지. 규칙표에는 바뀌는 단계만 담는다
    private boolean startsNewDuelReward(int level) {
        return level == ForgeRule.MIN_LEVEL
                || ForgeRule.duelReward(level, DuelResult.WIN) != ForgeRule.duelReward(level - 1, DuelResult.WIN);
    }
}
