package grep.teum.domain.game.forge.mapper;

import grep.teum.domain.game.forge.dto.ForgeRankRow;
import grep.teum.domain.game.forge.dto.response.ForgeRankingResponse.Ranker;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ForgeRankingMapper {

    // 랭킹 한 줄. 닉네임은 nicknames에서 찾는다. 무기 이름은 종류와 단계로 정해진다
    public Ranker toRanker(ForgeRankRow row, Map<Long, String> nicknames) {
        WeaponKind kind = WeaponKind.valueOf(row.getKind());
        return new Ranker(
                row.getRanking(),
                nicknames.get(row.getMemberId()),
                kind,
                Rarity.valueOf(row.getRarity()),
                kind.nameAt(row.getLevel()),
                row.getLevel(),
                row.getPower());
    }
}
