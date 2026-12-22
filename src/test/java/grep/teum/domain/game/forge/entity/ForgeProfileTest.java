package grep.teum.domain.game.forge.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.service.ForgeRule;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ForgeProfileTest {

    private static final LocalDate DAY_1 = LocalDate.of(2026, 12, 1);

    @Test
    void 처음_출석하면_200000골드와_연속_1일이다() {
        ForgeProfile profile = new ForgeProfile();

        assertThat(profile.attend(DAY_1)).isEqualTo(200_000);
        assertThat(profile.getAttendanceStreak()).isEqualTo(1);
        assertThat(profile.getGold()).isEqualTo(200_000);
        assertThat(profile.hasAttendedOn(DAY_1)).isTrue();
    }

    @Test
    void 어제도_출석했으면_연속이_이어지고_하루를_빠지면_1일부터_다시_센다() {
        ForgeProfile profile = new ForgeProfile();
        profile.attend(DAY_1);
        profile.attend(DAY_1.plusDays(1));

        assertThat(profile.getAttendanceStreak()).isEqualTo(2);

        profile.attend(DAY_1.plusDays(3));

        assertThat(profile.getAttendanceStreak()).isEqualTo(1);
    }

    @Test
    void 연속_7일째에는_보너스를_더_준다() {
        ForgeProfile profile = new ForgeProfile();
        for (int day = 0; day < 6; day++) {
            assertThat(profile.attend(DAY_1.plusDays(day))).isEqualTo(ForgeRule.ATTENDANCE_GOLD);
        }

        assertThat(profile.attend(DAY_1.plusDays(6)))
                .isEqualTo(ForgeRule.ATTENDANCE_GOLD + ForgeRule.STREAK_BONUS_GOLD);
        assertThat(profile.attend(DAY_1.plusDays(7))).isEqualTo(ForgeRule.ATTENDANCE_GOLD);
        assertThat(profile.getGold()).isEqualTo(8 * ForgeRule.ATTENDANCE_GOLD + ForgeRule.STREAK_BONUS_GOLD);
    }

    @Test
    void 같은_날_두_번_출석하면_거절하고_골드는_그대로다() {
        ForgeProfile profile = new ForgeProfile();
        profile.attend(DAY_1);

        assertThatThrownBy(() -> profile.attend(DAY_1))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORGE_ALREADY_ATTENDED_EXCEPTION);
        assertThat(profile.getGold()).isEqualTo(ForgeRule.ATTENDANCE_GOLD);
    }

    @Test
    void 결투를_한_번도_안_했으면_하루_횟수를_다_쓸_수_있다() {
        assertThat(new ForgeProfile().remainingDuels(DAY_1)).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY);
    }

    @Test
    void 결투는_하루_10번까지_신청하고_다음_날_다시_센다() {
        ForgeProfile profile = new ForgeProfile();
        for (int i = 0; i < ForgeRule.DUEL_LIMIT_PER_DAY; i++) {
            profile.countDuel(DAY_1);
        }

        assertThat(profile.remainingDuels(DAY_1)).isZero();
        assertThatThrownBy(() -> profile.countDuel(DAY_1))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORGE_DUEL_LIMIT_EXCEPTION);

        profile.countDuel(DAY_1.plusDays(1));
        assertThat(profile.remainingDuels(DAY_1.plusDays(1))).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY - 1);
    }

    @Test
    void 결투_결과를_승_무_패로_센다() {
        ForgeProfile profile = new ForgeProfile();
        profile.recordDuel(DuelResult.WIN);
        profile.recordDuel(DuelResult.WIN);
        profile.recordDuel(DuelResult.DRAW);
        profile.recordDuel(DuelResult.LOSE);

        assertThat(profile.getDuelWinCount()).isEqualTo(2);
        assertThat(profile.getDuelDrawCount()).isEqualTo(1);
        assertThat(profile.getDuelLoseCount()).isEqualTo(1);
    }
}
