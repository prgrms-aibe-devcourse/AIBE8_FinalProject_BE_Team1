package grep.teum.domain.game.forge.entity;

import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.service.ForgeRule;
import grep.teum.global.entity.BaseEntity;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원 한 명의 대장간 정보: 골드, 출석, 대표 무기, 결투 전적과 하루 횟수.
 *
 * <p>회원 테이블에 게임 값을 섞지 않으려고 따로 둔다. 회원은 member 도메인 데이터라 id만 둔다.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_forge_profile_member", columnNames = "member_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ForgeProfile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(nullable = false)
    private long gold;

    private LocalDate lastAttendanceDate;

    @Column(nullable = false)
    private int attendanceStreak;

    // 결투와 랭킹에 쓰는 무기
    private Long representativeWeaponId;

    // 신청한 결투와 방어한 결투를 합친 전적
    @Column(nullable = false)
    private int duelWinCount;

    @Column(nullable = false)
    private int duelDrawCount;

    @Column(nullable = false)
    private int duelLoseCount;

    // 오늘 결투를 신청한 횟수. 날짜가 바뀌면 0부터 다시 센다
    private LocalDate duelCountDate;

    @Column(nullable = false)
    private int duelCountToday;

    // 오늘 방어해서 보상을 받은 횟수. 넘으면 결투는 되지만 방어 보상은 0
    private LocalDate defenseRewardDate;

    @Column(nullable = false)
    private int defenseRewardToday;

    // 계정 전투력 보너스 (천분율). 일반 무기를 종류마다 처음 +20으로 만들 때 오르고 내려가지 않는다
    @Column(nullable = false)
    private int powerBonus;

    public ForgeProfile(Long memberId) {
        this.memberId = memberId;
    }

    public boolean hasAttendedOn(LocalDate today) {
        return today.equals(lastAttendanceDate);
    }

    // 출석하고 받은 골드를 돌려준다. 어제 출석했으면 연속 출석이 이어지고, 7일마다 보너스를 더 준다
    public long attend(LocalDate today) {
        if (hasAttendedOn(today)) {
            throw new BusinessException(ErrorCode.FORGE_ALREADY_ATTENDED_EXCEPTION);
        }
        boolean continued = today.minusDays(1).equals(lastAttendanceDate);
        attendanceStreak = continued ? attendanceStreak + 1 : 1;
        lastAttendanceDate = today;

        long reward = ForgeRule.ATTENDANCE_GOLD;
        if (attendanceStreak % ForgeRule.STREAK_BONUS_DAYS == 0) {
            reward += ForgeRule.STREAK_BONUS_GOLD;
        }
        gold += reward;
        return reward;
    }

    // 결투를 신청할 때 오늘 횟수를 하나 쓴다. 마지막으로 센 날이 오늘이 아니면 0부터 다시 센다
    public void countDuel(LocalDate today) {
        if (!today.equals(duelCountDate)) {
            duelCountDate = today;
            duelCountToday = 0;
        }
        if (duelCountToday >= ForgeRule.DUEL_LIMIT_PER_DAY) {
            throw new BusinessException(ErrorCode.FORGE_DUEL_LIMIT_EXCEPTION);
        }
        duelCountToday++;
    }

    public void recordDuel(DuelResult result) {
        switch (result) {
            case WIN -> duelWinCount++;
            case DRAW -> duelDrawCount++;
            case LOSE -> duelLoseCount++;
        }
    }

    // 오늘 더 신청할 수 있는 결투 횟수. 마지막으로 센 날이 오늘이 아니면 하루 횟수를 다 쓸 수 있다
    public int remainingDuels(LocalDate today) {
        int usedToday = today.equals(duelCountDate) ? duelCountToday : 0;
        return ForgeRule.DUEL_LIMIT_PER_DAY - usedToday;
    }

    public void spendGold(long amount) {
        if (gold < amount) {
            throw new BusinessException(ErrorCode.FORGE_NOT_ENOUGH_GOLD_EXCEPTION);
        }
        gold -= amount;
    }

    public void earnGold(long amount) {
        gold += amount;
    }

    // 방어 보상을 받고 실제로 받은 골드를 돌려준다. 오늘 받을 수 있는 횟수를 다 썼으면 0
    public long earnDefenseReward(long amount, LocalDate today) {
        if (!today.equals(defenseRewardDate)) {
            defenseRewardDate = today;
            defenseRewardToday = 0;
        }
        if (defenseRewardToday >= ForgeRule.DEFENSE_REWARD_LIMIT_PER_DAY) {
            return 0;
        }
        defenseRewardToday++;
        gold += amount;
        return amount;
    }

    public void addMasteryBonus() {
        powerBonus += ForgeRule.POWER_BONUS_PER_MASTERY;
    }

    // 무기가 하나도 없으면 null로 바꾼다 (결투·랭킹에 쓸 무기가 없어진다)
    public void changeRepresentative(Long weaponId) {
        this.representativeWeaponId = weaponId;
    }
}
