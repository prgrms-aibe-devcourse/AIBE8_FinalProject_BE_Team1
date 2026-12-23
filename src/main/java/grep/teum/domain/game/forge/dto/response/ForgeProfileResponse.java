package grep.teum.domain.game.forge.dto.response;

// 내 대장간 정보. 탈퇴했거나 닉네임이 없으면 nickname이 null. remainingDuels는 오늘 더 신청할 수 있는 결투 수.
// powerBonus: 계정 전투력 보너스(천분율).
public record ForgeProfileResponse(
        String nickname,
        long gold,
        boolean attendedToday,
        int attendanceStreak,
        Long representativeWeaponId,
        int duelWins,
        int duelDraws,
        int duelLosses,
        int remainingDuels,
        int powerBonus) {}
