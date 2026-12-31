package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.enums.Rarity;

/**
 * 강화 확률표와 게임 숫자. 밸런스를 바꿀 때는 이 파일만 고친다.
 *
 * <p>확률은 천분율(1000 = 100%)로 적는다. 파괴 0.5% 같은 작은 확률을 쓰려고.
 *
 * <p>+1 무기 하나가 부서지지 않고 그 단계에 닿을 확률은 일반이 +15 약 52%, +19 약 9.5%, 에픽이 +15 약 39%, +19 약 3.7%다. 희귀도마다 아래 표에 {@link Rarity}의 배수를 곱해서 쓴다.
 */
public final class ForgeRule {

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 20;
    public static final int LEVELS_PER_TIER = 5;
    public static final int CHANCE_TOTAL = 1000;
    // 무기마다 모습이 5가지 (+1~5, +6~10, +11~15, +16~19, +20)
    public static final int FORMS_PER_KIND = 5;
    // 무기를 만들 때 희귀도 확률은 만분율이다 (레전더리 0.9%·특별 0.2% 같은 작은 값을 쓰려고)
    public static final int FORGE_CHANCE_TOTAL = 10_000;
    public static final int MAX_SUCCESS = 950; // 배수를 곱해도 성공은 95%를 넘지 않는다

    public static final long FORGE_COST = 5_000;
    public static final long ATTENDANCE_GOLD = 200_000;
    public static final long STREAK_BONUS_GOLD = 100_000; // 7일 연속 출석할 때마다 (출석 보상의 절반)
    public static final int STREAK_BONUS_DAYS = 7;
    // 무기고는 10자루까지. 마음에 드는 무기만 남기고 나머지는 언제든 판다
    public static final int WEAPON_LIMIT = 10;

    // 계정 전투력 보너스는 천분율. 일반 무기를 종류마다 처음 +20으로 만들 때 0.4%씩, 25종을 모두 만들면 10%
    public static final int POWER_BONUS_TOTAL = 1000;
    public static final int POWER_BONUS_PER_MASTERY = 4;

    // 결투 신청도, 방어해서 받는 보상도 하루 10번까지
    public static final int DUEL_LIMIT_PER_DAY = 10;
    public static final int DEFENSE_REWARD_LIMIT_PER_DAY = 10;

    // 결투는 5번 치고받는다. 한 방 = 전투력 × 운(1 ± 10%), 점수 = 5번의 평균.
    // 한 방은 출렁여도 평균은 안정돼서, 1단계 낮은 쪽은 약 10%, 2단계 낮은 쪽은 1%도 이기지 못한다
    public static final int DUEL_ROUNDS = 5;
    public static final double DUEL_LUCK = 0.1;
    // 더미(AI)는 내 대표 무기와 같은 무기로 싸우되 실력은 94%. 계정 보너스가 없어도 약 95% 이긴다
    private static final int DUMMY_POWER_PERCENT = 94;
    public static final int DRAW_REWARD_PERCENT = 70; // 무승부 보상은 승 보상의 70%

    // 이겼을 때 보상 배수(%). 상대가 나보다 몇 단계 높았는지에 따라. 인덱스 = 단계 차이 + 3 (-3 이하 ~ +2 이상)
    private static final int[] WIN_REWARD_PERCENT_BY_GAP = {30, 50, 70, 100, 150, 200};
    public static final int MIN_GAP = -3;
    public static final int MAX_GAP = 2;
    private static final double POWER_PER_LEVEL = 1.05;

    // 성공 중 이만큼(%)은 한 번에 두 단계 오르는 도약이다
    private static final int JUMP_PERCENT_OF_SUCCESS = 10;

    // 에픽 기준 표. 인덱스 = 현재 단계. {성공(도약 포함), 하락, 파괴} (천분율). +1→+2 부터 +19→+20 까지. 나머지는 유지다
    // 오르기는 어렵게 두되 잘 부서지지는 않게 한다 (파괴 +5의 0.5% ~ +19의 7%). +19 두 자루를 만들어 +20에 도전할 수 있게. 하락은 +10부터
    private static final int[][] ENHANCE_TABLE = {
        null,
        {850, 0, 0},
        {800, 0, 0},
        {740, 0, 0},
        {680, 0, 0},
        {620, 0, 5},
        {560, 0, 8},
        {500, 0, 10},
        {450, 0, 15},
        {400, 0, 20},
        {330, 90, 25},
        {290, 105, 30},
        {255, 120, 35},
        {225, 135, 40},
        {195, 150, 45},
        {165, 158, 50},
        {140, 165, 55},
        {115, 173, 60},
        {90, 180, 65},
        {65, 188, 70},
    };

    // +10부터는 결투 보상이 커지므로 강화 비용도 크게 올린다. 인덱스 = 현재 단계 - 10
    private static final long[] HIGH_LEVEL_COST = {
        30_000, 60_000, 100_000, 200_000, 300_000, 500_000, 800_000, 1_200_000, 2_000_000, 3_000_000,
    };

    // +9까지 결투에서 이기면 받는 골드
    private static final long LOW_LEVEL_DUEL_WIN = 10_000;

    // +10부터 결투에서 이기면 받는 골드. 인덱스 = 현재 단계 - 10. 골드는 주로 결투로 벌고, 한 단계 오를 때마다 약 1.5~2배가 된다
    private static final long[] HIGH_LEVEL_DUEL_WIN = {
        200_000,
        400_000,
        800_000,
        1_400_000,
        2_000_000,
        3_000_000,
        4_000_000,
        6_000_000,
        10_000_000,
        14_000_000,
        20_000_000,
    };

    // 이 단계부터 파는 값은 강화비 공식 대신 아래 표를 쓴다
    private static final int HIGH_LEVEL_SELL = 10;

    // +10부터 파는 값 (일반 기준). 인덱스 = 현재 단계 - 10. 한 번도 실패하지 않은 강화비보다는 많고,
    // 가장 잘 버는 방법으로 되팔아도 클릭 한 번에 약 50G만 남는다 (돈은 결투로 번다). 값이나 확률을 바꾸면 다시 계산한다
    private static final long[] HIGH_LEVEL_SELL_PRICE = {
        15_000, 60_000, 150_000, 350_000, 750_000, 1_400_000, 2_600_000, 4_500_000, 8_000_000, 14_000_000, 23_000_000,
    };

    private ForgeRule() {}

    // 순서: {성공(+1), 유지, 하락, 파괴, 도약(+2)}. 성공에는 successPercent, 하락·파괴에는 riskPercent를 곱하고 남는 만큼을 유지로 둔다.
    // 도약은 성공에서 떼어 준다. +19에서는 두 단계 오를 곳이 없어서 도약이 없다
    public static int[] chancesAt(Rarity rarity, int level) {
        int[] base = ENHANCE_TABLE[level];
        int rise = Math.min(MAX_SUCCESS, percentOf(base[0], rarity.getSuccessPercent()));
        int jump = level + 2 <= MAX_LEVEL ? percentOf(rise, JUMP_PERCENT_OF_SUCCESS) : 0;
        int down = percentOf(base[1], rarity.getRiskPercent());
        int destroy = percentOf(base[2], rarity.getRiskPercent());
        return new int[] {rise - jump, CHANCE_TOTAL - rise - down - destroy, down, destroy, jump};
    }

    // 강화 비용: +9까지는 제곱으로 조금씩 (+1: 130, +9: 2,530), +10부터는 표대로 (30,000 ~ 3,000,000). 10G 단위로 맞춘다
    public static long enhanceCost(Rarity rarity, int level) {
        long base = level >= 10 ? HIGH_LEVEL_COST[level - 10] : Math.round((100 + 30.0 * level * level) / 10) * 10;
        return Math.round(base * rarity.getCostPercent() / 1000.0) * 10;
    }

    private static int percentOf(int value, int percent) {
        return (int) Math.round(value * percent / 100.0);
    }

    // 결투 기본 보상: 내 대표 무기 단계에 따라. +10부터는 단계마다 다르다. 무승부는 승의 70%
    public static long duelReward(int level, DuelResult result) {
        long win = level >= 10 ? HIGH_LEVEL_DUEL_WIN[level - 10] : LOW_LEVEL_DUEL_WIN;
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

    // 파는 값: +9까지는 이 단계까지 오는 데 든 강화 비용의 절반 정도, +10부터는 표대로
    public static long sellPrice(Rarity rarity, int level) {
        if (level >= HIGH_LEVEL_SELL) {
            return HIGH_LEVEL_SELL_PRICE[level - HIGH_LEVEL_SELL] * rarity.getHighLevelSellPercent() / 100;
        }
        long spent = 0;
        for (int l = MIN_LEVEL; l < level; l++) {
            spent += enhanceCost(rarity, l);
        }
        return Math.round((200 + spent / 2.0) * rarity.getSellMultiplier());
    }

    // 계정 보너스를 더한 전투력. 결투와 랭킹에 쓴다
    public static int boostedPower(int power, int powerBonus) {
        return (int) Math.round(power * (POWER_BONUS_TOTAL + powerBonus) / (double) POWER_BONUS_TOTAL);
    }

    // 내 대표 무기로 싸우는 더미의 전투력. 계정 보너스를 더하지 않은 무기 전투력을 받는다
    public static int dummyPower(int weaponPower) {
        return percentOf(weaponPower, DUMMY_POWER_PERCENT);
    }

    // 모습 번호. 0: +1~5, 1: +6~10, 2: +11~15, 3: +16~19, 4: +20
    public static int tierOf(int level) {
        if (level >= MAX_LEVEL) {
            return FORMS_PER_KIND - 1;
        }
        return Math.min((level - 1) / LEVELS_PER_TIER, FORMS_PER_KIND - 2);
    }
}
