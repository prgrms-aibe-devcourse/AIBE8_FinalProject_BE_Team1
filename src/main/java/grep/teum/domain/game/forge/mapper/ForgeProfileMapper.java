package grep.teum.domain.game.forge.mapper;

import grep.teum.domain.game.forge.dto.response.ForgeProfileResponse;
import grep.teum.domain.game.forge.entity.ForgeProfile;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
public class ForgeProfileMapper {

    // 오늘 출석했는지, 오늘 남은 결투 수는 today(한국 날짜) 기준으로 센다
    public ForgeProfileResponse toResponse(ForgeProfile profile, String nickname, LocalDate today) {
        return new ForgeProfileResponse(
                nickname,
                profile.getGold(),
                profile.hasAttendedOn(today),
                profile.getAttendanceStreak(),
                profile.getRepresentativeWeaponId(),
                profile.getDuelWinCount(),
                profile.getDuelDrawCount(),
                profile.getDuelLoseCount(),
                profile.remainingDuels(today),
                profile.getPowerBonus());
    }
}
