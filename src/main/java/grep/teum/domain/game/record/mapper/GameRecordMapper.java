package grep.teum.domain.game.record.mapper;

import grep.teum.domain.game.record.dto.OmokRankRow;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse.RecentGame;
import grep.teum.domain.game.record.dto.response.OmokRankingResponse.Ranker;
import grep.teum.domain.game.record.entity.OmokRecord;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class GameRecordMapper {

    // 그 회원 입장에서 본 한 판. 상대 닉네임은 nicknames에서 찾고, 없으면(탈퇴) null
    public RecentGame toRecentGame(OmokRecord record, Long memberId, Map<Long, String> nicknames) {
        return new RecentGame(
                record.getGameId(),
                nicknames.get(record.opponentOf(memberId)),
                record.resultOf(memberId),
                record.getMoveCount(),
                record.getCreatedAt());
    }

    // 랭킹 한 줄. 닉네임은 nicknames에서 찾고, 없으면(탈퇴) null
    public Ranker toRanker(OmokRankRow row, Map<Long, String> nicknames) {
        return new Ranker(
                row.getRanking(),
                nicknames.get(row.getMemberId()),
                row.getWinCount(),
                row.getLoseCount(),
                row.getDrawCount(),
                winRate(row));
    }

    private double winRate(OmokRankRow row) {
        int games = row.getWinCount() + row.getLoseCount() + row.getDrawCount();
        if (games == 0) {
            return 0;
        }
        return Math.round(row.getWinCount() * 1000.0 / games) / 10.0;
    }
}
