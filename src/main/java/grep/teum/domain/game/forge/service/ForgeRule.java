package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.enums.Rarity;

/**
 * 강화 확률표와 게임 숫자. 밸런스를 바꿀 때는 이 파일만 고친다.
 *
 * <p>확률은 천분율(1000 = 100%)로 적는다. 파괴 0.5% 같은 작은 확률을 쓰려고.
 *
 * <p>모의 실험(출석 + 결투 하루 10판, 승률 50% 가정)으로 맞췄다. +20까지 중간값은
 * 일반 약 18일, 희귀 약 36일, 에픽 약 59일이다. 수입은 대부분 결투 보상이라 출석 금액은 기간에 크게 영향을 주지 않는다. 희귀도마다 아래 표에 {@link Rarity}의 배수를 곱해서 쓴다.
 */
public final class ForgeRule {

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 20;
    public static final int LEVELS_PER_TIER = 5;
    public static final int CHANCE_TOTAL = 1000;
    // 무기마다 모습이 5가지 (+1~5, +6~10, +11~15, +16~19, +20)
    public static final int FORMS_PER_KIND = 5;
    // 무기를 만들 때 희귀도 확률은 만분율이다 (레전더리 0.25%·특별 0.05% 같은 작은 값을 쓰려고)
    public static final int FORGE_CHANCE_TOTAL = 10_000;
    public static final int MAX_SUCCESS = 950; // 배수를 곱해도 성공은 95%를 넘지 않는다

    public static final long FORGE_COST = 500;
    public static final long ATTENDANCE_GOLD = 200_000;
    public static final long STREAK_BONUS_GOLD = 100_000; // 7일 연속 출석할 때마다 (출석 보상의 절반)
    public static final int STREAK_BONUS_DAYS = 7;
    public static final int WEAPON_LIMIT = 20;

    // 결투 신청도, 방어해서 받는 보상도 하루 10번까지
    public static final int DUEL_LIMIT_PER_DAY = 10;
    public static final int DEFENSE_REWARD_LIMIT_PER_DAY = 10;

    // 결투 점수 = 대표 무기 전투력 × 운(1 ± 5%). 2단계 낮은 쪽이 운이 가장 좋고 상대가 가장 나쁘면 겨우 이긴다
    public static final double DUEL_LUCK = 0.05;
    public static final int DRAW_REWARD_PERCENT = 70; // 무승부 보상은 승 보상의 70%

    // 이겼을 때 보상 배수(%). 상대가 나보다 몇 단계 높았는지에 따라. 인덱스 = 단계 차이 + 3 (-3 이하 ~ +2 이상)
    private static final int[] WIN_REWARD_PERCENT_BY_GAP = {30, 50, 70, 100, 150, 200};
    public static final int MIN_GAP = -3;
    public static final int MAX_GAP = 2;
    private static final double POWER_PER_LEVEL = 1.05;

    // 에픽 기준 표. 인덱스 = 현재 단계. {성공, 유지, 하락, 파괴} (천분율). +1→+2 부터 +19→+20 까지.
    // 유지는 chancesAt이 1000에서 나머지를 빼서 다시 센다
    // 파괴는 +5부터 0.5%로 시작해서 +19에서 12%까지 오른다. 하락은 +10부터
    private static final int[][] ENHANCE_TABLE = {
        null,
        {900, 100, 0, 0},
        {850, 150, 0, 0},
        {800, 200, 0, 0},
        {750, 250, 0, 0},
        {700, 295, 0, 5},
        {650, 340, 0, 10},
        {600, 385, 0, 15},
        {550, 430, 0, 20},
        {500, 475, 0, 25},
        {450, 420, 100, 30},
        {400, 440, 120, 40},
        {360, 450, 140, 50},
        {330, 450, 160, 60},
        {300, 460, 170, 70},
        {270, 470, 180, 80},
        {240, 480, 190, 90},
        {210, 490, 200, 100},
        {180, 500, 210, 110},
        {150, 510, 220, 120},
    };

    // +10부터는 위 표의 성공 확률에 0.9배를 곱한다. 출석을 200,000G로 올린 만큼 +20까지 걸리는 기간을 늘린다 (#290)
    private static final int HIGH_LEVEL = 10;
    private static final int HIGH_LEVEL_SUCCESS_PERCENT = 90;

    // +10부터는 결투 보상이 커지므로 강화 비용도 크게 올린다. 인덱스 = 현재 단계 - 10
    private static final long[] HIGH_LEVEL_COST = {
        25_000, 32_000, 40_000, 50_000, 60_000, 75_000, 90_000, 105_000, 125_000, 150_000,
    };

    private ForgeRule() {}

    // 성공에는 successPercent, 하락·파괴에는 riskPercent를 곱하고 남는 만큼을 유지로 둔다
    public static int[] chancesAt(Rarity rarity, int level) {
        int[] base = ENHANCE_TABLE[level];
        int baseSuccess = level >= HIGH_LEVEL ? percentOf(base[0], HIGH_LEVEL_SUCCESS_PERCENT) : base[0];
        int success = Math.min(MAX_SUCCESS, percentOf(baseSuccess, rarity.getSuccessPercent()));
        int down = percentOf(base[2], rarity.getRiskPercent());
        int destroy = percentOf(base[3], rarity.getRiskPercent());
        return new int[] {success, CHANCE_TOTAL - success - down - destroy, down, destroy};
    }

    // 강화 비용: +9까지는 제곱으로 조금씩 (+1: 130, +9: 2,530), +10부터는 표대로 (25,000 ~ 150,000). 10G 단위로 맞춘다
    public static long enhanceCost(Rarity rarity, int level) {
        long base = level >= 10 ? HIGH_LEVEL_COST[level - 10] : Math.round((100 + 30.0 * level * level) / 10) * 10;
        return Math.round(base * rarity.getCostPercent() / 1000.0) * 10;
    }

    private static int percentOf(int value, int percent) {
        return (int) Math.round(value * percent / 100.0);
    }

    // 결투 기본 보상: 내 대표 무기 단계에 따라. +10부터는 쓸 만한 무기로 보고 크게 준다. 무승부는 승의 70%
    public static long duelReward(int level, DuelResult result) {
        long win = level >= 15 ? 200_000 : level >= 10 ? 100_000 : 5_000;
        return switch (result) {
            case WIN -> win;
            case DRAW -> win * DRAW_REWARD_PERCENT / 100;
            case LOSE -> win / 5;
        };
    }

    // 결투로 받는 골드: 기본 보상에, 이겼으면 상대와의 단계 차이 배수를 곱한다
    public static long duelReward(int level, DuelResult result, int myPower, int opponentPower) {
        long base = duelReward(level, result);
        if (result != DuelResult.WIN) {
            return base;
        }
        return base * winRewardPercent(myPower, opponentPower) / 100;
    }

    // 이겼을 때 보상 배수(%). 센 상대를 이길수록 많이, 약한 상대를 이길수록 적게 준다
    public static int winRewardPercent(int myPower, int opponentPower) {
        return winRewardPercentAtGap(levelGap(myPower, opponentPower));
    }

    // 단계 차이가 MIN_GAP보다 작거나 MAX_GAP보다 크면 끝 값을 쓴다
    public static int winRewardPercentAtGap(int gap) {
        return WIN_REWARD_PERCENT_BY_GAP[Math.clamp(gap, MIN_GAP, MAX_GAP) - MIN_GAP];
    }

    // 상대가 나보다 몇 단계 높은지. 희귀도가 달라도 같은 기준으로 세려고 전투력 비율을 1.05배 단위로 바꾼다
    static int levelGap(int myPower, int opponentPower) {
        return (int) Math.round(Math.log((double) opponentPower / myPower) / Math.log(POWER_PER_LEVEL));
    }

    // 전투력: 희귀도 기본값에서 한 단계마다 5%씩 커진다
    public static int power(Rarity rarity, int level) {
        return (int) Math.round(rarity.getBasePower() * Math.pow(POWER_PER_LEVEL, level - 1));
    }

    // 파는 값: 이 단계까지 오는 데 든 강화 비용의 절반 정도
    public static long sellPrice(Rarity rarity, int level) {
        long spent = 0;
        for (int l = MIN_LEVEL; l < level; l++) {
            spent += enhanceCost(rarity, l);
        }
        return Math.round((200 + spent / 2.0) * rarity.getSellMultiplier());
    }

    // 모습 번호. 0: +1~5, 1: +6~10, 2: +11~15, 3: +16~19, 4: +20
    public static int tierOf(int level) {
        if (level >= MAX_LEVEL) {
            return FORMS_PER_KIND - 1;
        }
        return Math.min((level - 1) / LEVELS_PER_TIER, FORMS_PER_KIND - 2);
    }
}
