package grep.teum.domain.game.forge.dto.response;

import grep.teum.domain.game.forge.enums.WeaponKind;
import java.util.List;

// 내 도감. discovered는 모은 칸(먼저 모은 것부터), total은 전체 칸 수 (무기 수 × 모습 5가지)
public record ForgeCollectionResponse(List<Entry> discovered, int total) {

    // tier: 0: +1~5, 1: +6~10, 2: +11~15, 3: +16~19, 4: +20
    public record Entry(WeaponKind kind, int tier) {}
}
