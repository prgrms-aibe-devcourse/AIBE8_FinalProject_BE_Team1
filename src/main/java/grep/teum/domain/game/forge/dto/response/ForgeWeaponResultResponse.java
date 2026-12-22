package grep.teum.domain.game.forge.dto.response;

// 무기를 새로 만들거나 각성한 결과. gold는 그 뒤 가진 골드, newDiscovery는 도감에 처음 남았는지
public record ForgeWeaponResultResponse(ForgeWeaponResponse weapon, long gold, boolean newDiscovery) {}
