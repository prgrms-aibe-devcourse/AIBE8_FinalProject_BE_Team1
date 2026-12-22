package grep.teum.domain.game.forge.dto.response;

import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import java.util.List;

// 무기 랭킹 한 쪽 (20명). hasNext면 다음 쪽(page + 1)이 있다
public record ForgeRankingResponse(List<Ranker> rankers, boolean hasNext) {

    // 한 사람과 그 사람의 대표 무기. rank는 전체 랭킹에서의 순위 (닉네임으로 찾아도 그대로)
    public record Ranker(
            long rank, String nickname, WeaponKind kind, Rarity rarity, String name, int level, int power) {}
}
