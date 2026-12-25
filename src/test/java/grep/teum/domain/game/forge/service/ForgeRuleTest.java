package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponType;
import java.util.Arrays;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ForgeRuleTest {

    @Test
    void 모든_희귀도_모든_단계의_확률을_더하면_1000이고_음수가_없다() {
        for (Rarity rarity : Rarity.values()) {
            for (int level = ForgeRule.MIN_LEVEL; level < ForgeRule.MAX_LEVEL; level++) {
                int[] chances = ForgeRule.chancesAt(rarity, level);
                assertThat(Arrays.stream(chances).sum())
                        .as("%s +%d", rarity, level)
                        .isEqualTo(ForgeRule.CHANCE_TOTAL);
                assertThat(Arrays.stream(chances).min().orElseThrow())
                        .as("%s +%d", rarity, level)
                        .isNotNegative();
                assertThat(chances[0] + chances[4]).isLessThanOrEqualTo(ForgeRule.MAX_SUCCESS);
            }
        }
    }

    @Test
    void 파괴는_플러스5부터_생기고_단계가_오를수록_커진다() {
        for (Rarity rarity : Rarity.values()) {
            assertThat(ForgeRule.chancesAt(rarity, 4)[3]).isZero();
            assertThat(ForgeRule.chancesAt(rarity, 5)[3]).isPositive();
            for (int level = 6; level < ForgeRule.MAX_LEVEL; level++) {
                assertThat(ForgeRule.chancesAt(rarity, level)[3])
                        .as("%s +%d", rarity, level)
                        .isGreaterThan(ForgeRule.chancesAt(rarity, level - 1)[3]);
            }
        }
    }

    @Test
    void 에픽은_기준표를_그대로_쓰고_성공의_10퍼센트는_도약이다() {
        assertThat(ForgeRule.chancesAt(Rarity.EPIC, 5)).containsExactly(558, 375, 0, 5, 62);
        assertThat(ForgeRule.chancesAt(Rarity.EPIC, 9)).containsExactly(360, 580, 0, 20, 40);
        assertThat(ForgeRule.chancesAt(Rarity.EPIC, 10)).containsExactly(297, 525, 120, 25, 33);
        assertThat(ForgeRule.chancesAt(Rarity.EPIC, 18)).containsExactly(81, 605, 240, 65, 9);
        assertThat(ForgeRule.chancesAt(Rarity.EPIC, 19)).containsExactly(65, 615, 250, 70, 0);
        assertThat(ForgeRule.enhanceCost(Rarity.EPIC, 1)).isEqualTo(130);
        assertThat(ForgeRule.enhanceCost(Rarity.EPIC, 19)).isEqualTo(3_000_000);
    }

    @Test
    void 흔한_무기일수록_강화가_쉽고_싸다() {
        for (int level = ForgeRule.MIN_LEVEL; level < ForgeRule.MAX_LEVEL; level++) {
            int[] common = ForgeRule.chancesAt(Rarity.COMMON, level);
            int[] rare = ForgeRule.chancesAt(Rarity.RARE, level);
            int[] epic = ForgeRule.chancesAt(Rarity.EPIC, level);
            assertThat(common[0]).as("+%d 성공", level).isGreaterThanOrEqualTo(rare[0]);
            assertThat(rare[0]).as("+%d 성공", level).isGreaterThanOrEqualTo(epic[0]);
            assertThat(common[3]).as("+%d 파괴", level).isLessThanOrEqualTo(rare[3]);
            assertThat(rare[3]).as("+%d 파괴", level).isLessThanOrEqualTo(epic[3]);
            assertThat(ForgeRule.enhanceCost(Rarity.COMMON, level))
                    .isLessThan(ForgeRule.enhanceCost(Rarity.EPIC, level));
        }
    }

    @Test
    void 강화_비용은_단계가_오를수록_커진다() {
        for (Rarity rarity : Rarity.values()) {
            for (int level = ForgeRule.MIN_LEVEL + 1; level < ForgeRule.MAX_LEVEL; level++) {
                assertThat(ForgeRule.enhanceCost(rarity, level))
                        .isGreaterThan(ForgeRule.enhanceCost(rarity, level - 1));
            }
        }
    }

    @Test
    void 각성하면_전투력이_조금_오른다() {
        assertThat(ForgeRule.power(Rarity.EPIC, Rarity.COMMON.getAwakenLevel()))
                .isGreaterThan(ForgeRule.power(Rarity.COMMON, ForgeRule.MAX_LEVEL));
        assertThat(ForgeRule.power(Rarity.EPIC, Rarity.RARE.getAwakenLevel()))
                .isGreaterThan(ForgeRule.power(Rarity.RARE, ForgeRule.MAX_LEVEL));
        assertThat(ForgeRule.power(Rarity.LEGENDARY, Rarity.EPIC.getAwakenLevel()))
                .isGreaterThan(ForgeRule.power(Rarity.EPIC, ForgeRule.MAX_LEVEL));
    }

    @Test
    void 무기를_만들_때_희귀도_확률을_더하면_만분율_전체다() {
        assertThat(Arrays.stream(Rarity.values())
                        .mapToInt(Rarity::getForgeChance)
                        .sum())
                .isEqualTo(ForgeRule.FORGE_CHANCE_TOTAL);
    }

    @Test
    void 이름은_5단계마다_바뀌고_플러스20은_따로다() {
        assertThat(WeaponKind.WANDERER.nameAt(5)).isEqualTo("녹슨 장검");
        assertThat(WeaponKind.WANDERER.nameAt(6)).isEqualTo("손질한 장검");
        assertThat(WeaponKind.WANDERER.nameAt(19)).isEqualTo("귀향하는 용사의 장검");
        assertThat(WeaponKind.WANDERER.nameAt(20)).isEqualTo("전설이 된 여행자의 검");
        assertThat(WeaponKind.WANDERER.getName()).isEqualTo("전설이 된 여행자의 검");
    }

    @Test
    void 결투_보상은_플러스10부터_단계마다_오르고_무승부는_승의_70퍼센트다() {
        assertThat(ForgeRule.duelReward(9, DuelResult.WIN)).isEqualTo(10_000);
        assertThat(ForgeRule.duelReward(9, DuelResult.DRAW)).isEqualTo(7_000);
        assertThat(ForgeRule.duelReward(9, DuelResult.LOSE)).isEqualTo(2_000);
        assertThat(ForgeRule.duelReward(10, DuelResult.WIN)).isEqualTo(200_000);
        assertThat(ForgeRule.duelReward(15, DuelResult.WIN)).isEqualTo(3_000_000);
        assertThat(ForgeRule.duelReward(15, DuelResult.DRAW)).isEqualTo(2_100_000);
        assertThat(ForgeRule.duelReward(15, DuelResult.LOSE)).isEqualTo(600_000);
        assertThat(ForgeRule.duelReward(20, DuelResult.WIN)).isEqualTo(20_000_000);
        for (int level = 10; level <= ForgeRule.MAX_LEVEL; level++) {
            assertThat(ForgeRule.duelReward(level, DuelResult.WIN))
                    .as("+%d", level)
                    .isGreaterThan(ForgeRule.duelReward(level - 1, DuelResult.WIN));
        }
    }

    @Test
    void 센_상대를_이길수록_보상_배수가_크다() {
        int me = ForgeRule.power(Rarity.EPIC, 10);

        assertThat(ForgeRule.winRewardPercent(me, ForgeRule.power(Rarity.EPIC, 15)))
                .isEqualTo(200);
        assertThat(ForgeRule.winRewardPercent(me, ForgeRule.power(Rarity.EPIC, 12)))
                .isEqualTo(200);
        assertThat(ForgeRule.winRewardPercent(me, ForgeRule.power(Rarity.EPIC, 11)))
                .isEqualTo(150);
        assertThat(ForgeRule.winRewardPercent(me, me)).isEqualTo(100);
        assertThat(ForgeRule.winRewardPercent(me, ForgeRule.power(Rarity.EPIC, 9)))
                .isEqualTo(70);
        assertThat(ForgeRule.winRewardPercent(me, ForgeRule.power(Rarity.EPIC, 8)))
                .isEqualTo(50);
        assertThat(ForgeRule.winRewardPercent(me, ForgeRule.power(Rarity.EPIC, 7)))
                .isEqualTo(30);
        assertThat(ForgeRule.winRewardPercent(me, ForgeRule.power(Rarity.EPIC, 1)))
                .isEqualTo(30);
    }

    @Test
    void 희귀도가_달라도_전투력_비율로_단계_차이를_센다() {
        // 일반 +20(253)과 에픽 +10(264)은 한 단계쯤 차이 난다
        assertThat(ForgeRule.levelGap(ForgeRule.power(Rarity.COMMON, 20), ForgeRule.power(Rarity.EPIC, 10)))
                .isEqualTo(1);
    }

    @Test
    void 같은_무기의_더미는_약_95퍼센트_이기고_친구는_1단계_높으면_약_10퍼센트_2단계_높으면_거의_못_이긴다() {
        int me = ForgeRule.power(Rarity.EPIC, 15);

        assertThat(winRate(me, ForgeRule.dummyPower(me))).isBetween(0.94, 0.97);
        assertThat(winRate(me, me)).isBetween(0.48, 0.52);
        assertThat(winRate(me, ForgeRule.power(Rarity.EPIC, 16))).isBetween(0.08, 0.11);
        assertThat(winRate(me, ForgeRule.power(Rarity.EPIC, 17))).isLessThan(0.01);
    }

    // 정해진 난수로 5합 결투를 5만 판 돌린 승률 (늘 같은 값이 나온다)
    private static double winRate(int myPower, int opponentPower) {
        ForgeDice dice = new ForgeDice(new Random(1));
        int games = 50_000;
        int wins = 0;
        for (int game = 0; game < games; game++) {
            double lead = 0;
            for (int round = 0; round < ForgeRule.DUEL_ROUNDS; round++) {
                lead += myPower * dice.rollDuelLuck() - opponentPower * dice.rollDuelLuck();
            }
            wins += lead > 0 ? 1 : 0;
        }
        return wins / (double) games;
    }

    @Test
    void 결투로_받는_골드는_이겼을_때만_상대와의_단계_차이_배수를_곱한다() {
        int me = ForgeRule.power(Rarity.EPIC, 10);
        int oneLevelUp = ForgeRule.power(Rarity.EPIC, 11);

        assertThat(ForgeRule.duelReward(10, DuelResult.WIN, me, me)).isEqualTo(200_000);
        assertThat(ForgeRule.duelReward(10, DuelResult.WIN, me, oneLevelUp)).isEqualTo(300_000);
        assertThat(ForgeRule.duelReward(10, DuelResult.DRAW, me, oneLevelUp)).isEqualTo(140_000);
        assertThat(ForgeRule.duelReward(10, DuelResult.LOSE, me, oneLevelUp)).isEqualTo(40_000);
    }

    @Test
    void 파는_값은_플러스9까지_강화비의_절반이고_플러스10부터_한_번도_실패하지_않은_강화비보다_많다() {
        for (Rarity rarity : Rarity.values()) {
            long spent = ForgeRule.FORGE_COST;
            for (int level = 1; level <= ForgeRule.MAX_LEVEL; level++) {
                if (level >= 10) {
                    assertThat(ForgeRule.sellPrice(rarity, level))
                            .as(rarity + " +" + level)
                            .isGreaterThan(spent);
                }
                if (level > 1) {
                    assertThat(ForgeRule.sellPrice(rarity, level))
                            .as(rarity + " +" + level)
                            .isGreaterThan(ForgeRule.sellPrice(rarity, level - 1));
                }
                if (level < ForgeRule.MAX_LEVEL) {
                    spent += ForgeRule.enhanceCost(rarity, level);
                }
            }
        }
        assertThat(ForgeRule.sellPrice(Rarity.COMMON, 5)).isEqualTo(720);
        assertThat(ForgeRule.sellPrice(Rarity.COMMON, 10)).isEqualTo(15_000);
        assertThat(ForgeRule.sellPrice(Rarity.RARE, 10)).isEqualTo(19_500);
    }

    @Test
    void 일반_무기를_모두_플러스20으로_만들면_전투력이_10퍼센트_오른다() {
        long commons = Arrays.stream(WeaponKind.values())
                .filter(kind -> kind.getRarity() == Rarity.COMMON)
                .count();
        int fullBonus = (int) commons * ForgeRule.POWER_BONUS_PER_MASTERY;

        assertThat(fullBonus).isEqualTo(100);
        assertThat(ForgeRule.boostedPower(253, 0)).isEqualTo(253);
        assertThat(ForgeRule.boostedPower(253, 4)).isEqualTo(254);
        assertThat(ForgeRule.boostedPower(430, fullBonus)).isEqualTo(473);
    }

    @Test
    void 모습은_5가지다() {
        assertThat(ForgeRule.tierOf(1)).isZero();
        assertThat(ForgeRule.tierOf(5)).isZero();
        assertThat(ForgeRule.tierOf(6)).isEqualTo(1);
        assertThat(ForgeRule.tierOf(16)).isEqualTo(3);
        assertThat(ForgeRule.tierOf(19)).isEqualTo(3);
        assertThat(ForgeRule.tierOf(20)).isEqualTo(4);
    }

    @Test
    void 무기는_종류마다_일반5_희귀3_에픽2_레전더리1_특별1이고_지팡이만_레전더리가_2개다() {
        for (WeaponType type : WeaponType.values()) {
            Map<Rarity, Long> counts = Arrays.stream(WeaponKind.values())
                    .filter(kind -> kind.getType() == type)
                    .collect(Collectors.groupingBy(WeaponKind::getRarity, Collectors.counting()));
            long legendary = type == WeaponType.STAFF ? 2 : 1;
            assertThat(counts)
                    .as(type.name())
                    .containsExactlyInAnyOrderEntriesOf(Map.of(
                            Rarity.COMMON,
                            5L,
                            Rarity.RARE,
                            3L,
                            Rarity.EPIC,
                            2L,
                            Rarity.LEGENDARY,
                            legendary,
                            Rarity.SPECIAL,
                            1L));
        }
        assertThat(WeaponKind.values()).hasSize(61);
        assertThat(WeaponKind.values())
                .allSatisfy(kind -> assertThat(kind.getForms()).hasSize(ForgeRule.FORMS_PER_KIND));
    }

    @Test
    void 각성하는_희귀도와_못_하는_희귀도() {
        assertThat(Rarity.COMMON.awakenRarity()).isEqualTo(Rarity.EPIC);
        assertThat(Rarity.RARE.awakenRarity()).isEqualTo(Rarity.EPIC);
        assertThat(Rarity.EPIC.awakenRarity()).isEqualTo(Rarity.LEGENDARY);
        assertThat(Rarity.LEGENDARY.awakenRarity()).isNull();
        assertThat(Rarity.SPECIAL.awakenRarity()).isNull();
    }
}
