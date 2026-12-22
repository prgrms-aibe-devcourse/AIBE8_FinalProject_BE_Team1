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

    // 결투 기본 보상이 바뀌는 단계 (ForgeRule.duelReward)
    private static final List<Integer> DUEL_REWARD_LEVELS = List.of(1, 10, 15);

    public ForgeCatalogResponse toResponse() {
        return new ForgeCatalogResponse(
                Arrays.stream(WeaponKind.values()).map(this::toKind).toList(),
                Arrays.stream(Rarity.values()).map(this::toRarityInfo).toList(),
                ForgeRule.FORGE_COST,
                ForgeRule.ATTENDANCE_GOLD,
                ForgeRule.STREAK_BONUS_GOLD,
                ForgeRule.STREAK_BONUS_DAYS,
                ForgeRule.WEAPON_LIMIT,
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
        return new Step(level, ForgeRule.enhanceCost(rarity, level), chances[0], chances[1], chances[2], chances[3]);
    }

    private DuelRule toDuelRule() {
        List<DuelReward> rewards = DUEL_REWARD_LEVELS.stream()
                .map(level -> new DuelReward(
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
}
