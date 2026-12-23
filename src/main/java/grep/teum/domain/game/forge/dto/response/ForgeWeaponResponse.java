package grep.teum.domain.game.forge.dto.response;

import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponStatus;
import grep.teum.domain.game.forge.enums.WeaponType;

/**
 * 무기 1자루. 다음 강화 비용·확률과 파는 값까지 담아서 화면이 따로 계산하지 않게 한다.
 *
 * <p>+20이면 더 강화할 수 없어 nextCost·nextChances가 null.
 * power는 계정 보너스를 뺀 무기의 전투력이다. tier는 모습 번호 (0: +1~5, 1: +6~10, 2: +11~15, 3: +16~19, 4: +20).
 * locked면 팔 수 없다. 추억의 서고 무기는 sellPrice·awakenable·representative·locked를 쓰지 않는다.
 */
public record ForgeWeaponResponse(
        Long id,
        WeaponKind kind,
        WeaponType type,
        Rarity rarity,
        String name,
        int level,
        int tier,
        int power,
        int bestLevel,
        WeaponStatus status,
        Long nextCost,
        Chances nextChances,
        long sellPrice,
        boolean awakenable,
        boolean representative,
        boolean locked) {

    // 다음 강화의 결과별 확률 (천분율, 합 1000). jump는 한 번에 두 단계 오르는 도약
    public record Chances(int success, int keep, int down, int destroy, int jump) {}
}
