package grep.teum.domain.game.record.mapper;

import grep.teum.domain.game.record.dto.OmokRankRow;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse.RecentGame;
import grep.teum.domain.game.record.dto.response.OmokRankingResponse.Ranker;
import grep.teum.domain.game.record.entity.OmokRecord;
import grep.teum.domain.game.record.entity.OmokStat;
import grep.teum.domain.game.record.enums.OmokTier;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class GameRecordMapper {

    // 대국자 한 사람. 티어는 점수로 정한다
    public GamePlayerResponse toPlayer(String nickname, OmokStat stat) {
        return new GamePlayerResponse(
                nickname,
                stat.getScore(),
                OmokTier.of(stat.getScore()),
                stat.getWinCount(),
                stat.getLoseCount(),
                stat.getDrawCount(),
                stat.getWinStreak(),
                stat.getBestWinStreak());
    }

    // 둔 판이 없는 대국자. 처음 점수에서 시작한다
    public GamePlayerResponse toNewPlayer(String nickname) {
        int score = OmokStat.START_SCORE;
        return new GamePlayerResponse(nickname, score, OmokTier.of(score), 0, 0, 0, 0, 0);
    }

    // 그 회원 입장에서 본 한 판. 상대 닉네임은 nicknames에서 찾고, 없으면(탈퇴) null
    public RecentGame toRecentGame(OmokRecord record, Long memberId, Map<Long, String> nicknames) {
        return new RecentGame(
                record.getGameId(),
                nicknames.get(record.opponentOf(memberId)),
                record.resultOf(memberId),
                record.getMoveCount(),
                record.getCreatedAt());
    }

    // 랭킹 한 줄. 닉네임은 nicknames에서 찾는다
    public Ranker toRanker(OmokRankRow row, Map<Long, String> nicknames) {
        return new Ranker(
                row.getRanking(),
                nicknames.get(row.getMemberId()),
                row.getScore(),
                OmokTier.of(row.getScore()),
                row.getWinCount(),
                row.getLoseCount(),
                row.getDrawCount(),
                winRate(row),
                row.getWinStreak());
    }

    private double winRate(OmokRankRow row) {
        int games = row.getWinCount() + row.getLoseCount() + row.getDrawCount();
        if (games == 0) {
            return 0;
        }
        return Math.round(row.getWinCount() * 1000.0 / games) / 10.0;
    }
}
