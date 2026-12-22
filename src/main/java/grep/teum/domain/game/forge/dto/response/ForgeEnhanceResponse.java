package grep.teum.domain.game.forge.dto.response;

import grep.teum.domain.game.forge.enums.EnhanceResult;

// 강화 결과. 부서졌으면 weapon.status가 DESTROYED. tierChanged는 이름·모습이 바뀌는 단계(+6·+11·+16)에 올랐는지
public record ForgeEnhanceResponse(
        EnhanceResult result, ForgeWeaponResponse weapon, long gold, boolean tierChanged, boolean newDiscovery) {}
