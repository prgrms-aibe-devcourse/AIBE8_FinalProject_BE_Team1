package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import java.util.Arrays;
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
                assertThat(chances[0]).isLessThanOrEqualTo(ForgeRule.MAX_SUCCESS);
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
    void 에픽은_기준표를_그대로_쓰고_플러스10부터는_성공만_0점9배다() {
        assertThat(ForgeRule.chancesAt(Rarity.EPIC, 5)).containsExactly(700, 295, 0, 5);
        assertThat(ForgeRule.chancesAt(Rarity.EPIC, 9)).containsExactly(500, 475, 0, 25);
        assertThat(ForgeRule.chancesAt(Rarity.EPIC, 10)).containsExactly(405, 465, 100, 30);
        assertThat(ForgeRule.chancesAt(Rarity.EPIC, 19)).containsExactly(135, 525, 220, 120);
        assertThat(ForgeRule.enhanceCost(Rarity.EPIC, 1)).isEqualTo(130);
        assertThat(ForgeRule.enhanceCost(Rarity.EPIC, 19)).isEqualTo(150_000);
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
    }

    @Test
    void 무기를_만들_때_희귀도_확률을_더하면_100이다() {
        assertThat(Arrays.stream(Rarity.values())
                        .mapToInt(Rarity::getForgeChance)
                        .sum())
                .isEqualTo(100);
    }

    @Test
    void 이름은_5단계마다_바뀐다() {
        assertThat(WeaponKind.WANDERER.nameAt(5)).isEqualTo("녹슨 여행자의 검");
        assertThat(WeaponKind.WANDERER.nameAt(6)).isEqualTo("여행자의 장검");
        assertThat(WeaponKind.WANDERER.nameAt(20)).isEqualTo("귀향하는 용사의 검");
    }

    @Test
    void 결투_보상은_플러스10부터_크게_오르고_무승부는_승의_70퍼센트다() {
        assertThat(ForgeRule.duelReward(9, DuelResult.WIN)).isEqualTo(5_000);
        assertThat(ForgeRule.duelReward(9, DuelResult.DRAW)).isEqualTo(3_500);
        assertThat(ForgeRule.duelReward(9, DuelResult.LOSE)).isEqualTo(1_000);
        assertThat(ForgeRule.duelReward(10, DuelResult.WIN)).isEqualTo(100_000);
        assertThat(ForgeRule.duelReward(15, DuelResult.WIN)).isEqualTo(200_000);
        assertThat(ForgeRule.duelReward(15, DuelResult.DRAW)).isEqualTo(140_000);
        assertThat(ForgeRule.duelReward(15, DuelResult.LOSE)).isEqualTo(40_000);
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
    void 운이_끝까지_갈리면_2단계_낮은_쪽은_겨우_이기고_3단계_낮은_쪽은_못_이긴다() {
        double best = 1 + ForgeRule.DUEL_LUCK;
        double worst = 1 - ForgeRule.DUEL_LUCK;
        int low = ForgeRule.power(Rarity.EPIC, 10);

        assertThat(low * best).isGreaterThan(ForgeRule.power(Rarity.EPIC, 12) * worst);
        assertThat(low * best).isLessThan(ForgeRule.power(Rarity.EPIC, 13) * worst);
    }

    @Test
    void 결투로_받는_골드는_이겼을_때만_상대와의_단계_차이_배수를_곱한다() {
        int me = ForgeRule.power(Rarity.EPIC, 10);
        int oneLevelUp = ForgeRule.power(Rarity.EPIC, 11);

        assertThat(ForgeRule.duelReward(10, DuelResult.WIN, me, me)).isEqualTo(100_000);
        assertThat(ForgeRule.duelReward(10, DuelResult.WIN, me, oneLevelUp)).isEqualTo(150_000);
        assertThat(ForgeRule.duelReward(10, DuelResult.DRAW, me, oneLevelUp)).isEqualTo(70_000);
        assertThat(ForgeRule.duelReward(10, DuelResult.LOSE, me, oneLevelUp)).isEqualTo(20_000);
    }
}
