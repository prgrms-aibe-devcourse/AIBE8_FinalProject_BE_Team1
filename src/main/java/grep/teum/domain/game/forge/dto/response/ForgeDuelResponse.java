package grep.teum.domain.game.forge.dto.response;

import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 결투 한 판 (내 입장). 점수는 5번 친 타격(전투력 × 운 0.9 ~ 1.1)의 평균을 소수점 둘째 자리까지 남긴 값이고, 이 값끼리 비교해 결과를 정했다.
 *
 * <p>더미와 겨뤘으면 dummy가 true이고 opponentNickname·opponentWeapon이 null이다 (더미는 내 대표 무기와 같은 무기로 싸우고 전투력은 94%).
 * 친구가 신청해 내가 방어한 판이면 defended가 true다. 상대가 탈퇴했으면 opponentNickname이 null이다.
 */
public record ForgeDuelResponse(
        Long id,
        DuelResult result,
        BigDecimal myScore,
        BigDecimal opponentScore,
        DuelWeapon myWeapon,
        boolean dummy,
        boolean defended,
        String opponentNickname,
        DuelWeapon opponentWeapon,
        int opponentPower,
        long rewardGold,
        LocalDateTime duelAt) {

    // 결투 때의 무기 (그 뒤 강화되거나 부서져도 결투 때 값 그대로)
    public record DuelWeapon(WeaponKind kind, Rarity rarity, String name, int level, int power) {}
}
